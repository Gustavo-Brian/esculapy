package ucb.app.esculapy;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MarketplaceIT {
    @LocalServerPort int port;
    @Autowired JdbcTemplate sql;
    @Autowired ObjectMapper mapper;
    final HttpClient http = HttpClient.newHttpClient();
    final String suffix = UUID.randomUUID().toString();
    final String password = UUID.randomUUID().toString();
    String admin, shop, buyer, other;
    long address;

    private HttpResponse<String> send(String method, String path, String token, Object body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(20));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.header("Content-Type", "application/json");
        return http.send(request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode ok(String method, String path, String token, Object body) throws Exception {
        var result = send(method, "/api" + path, token, body);
        assertThat(result.statusCode()).as(method + " " + path).isEqualTo(200);
        return mapper.readTree(result.body()).required("data");
    }

    private String client(String id) throws Exception {
        return ok("POST", "/auth/register/cliente", null, Map.of("nome", "Cliente teste",
                "email", id + "@example.invalid", "cpf", id, "senha", password)).required("token").asText();
    }

    @BeforeAll
    void setup() throws Exception {
        admin = ok("POST", "/auth/login", null, Map.of("email", System.getenv("ADMIN_EMAIL"),
                "senha", System.getenv("ADMIN_PASSWORD"))).required("token").asText();
        String email = "shop" + suffix + "@example.invalid";
        shop = ok("POST", "/auth/register/farmacia", null, Map.of("email", email, "senha", password,
                "nomeFantasia", "Farmácia Teste", "razaoSocial", "Teste", "cnpj", suffix, "crfJ", suffix,
                "emailContato", email, "numeroCelularContato", "00000000000")).required("token").asText();
        assertThat(send("GET", "/api/farmacia-admin/estoque", shop, null).statusCode()).isEqualTo(403);
        long id = sql.queryForObject("select id from farmacias where cnpj=?", Long.class, suffix);
        ok("POST", "/admin/farmacias/" + id + "/aprovar", admin, null);
        buyer = client("a" + suffix);
        other = client("b" + suffix);
        address = ok("POST", "/enderecos", buyer, Map.of("cep", "00000000","logradouro", "Rua Teste",
                "numero", "1", "bairro", "Centro", "cidade", "Teste", "estado", "DF", "tipo", "Casa")).required("id").asLong();
    }

    private long offer(int units) throws Exception {
        return offer(units, "NAO_EXIGIDO");
    }

    private long offer(int units, String prescription) throws Exception {
        var code = UUID.randomUUID().toString();
        long product = ok("POST", "/admin/catalogo", admin, Map.of("nome", "Produto Teste", "ean", code,
                "codigoRegistroMS", code, "laboratorio", "Teste", "principioAtivo", "Teste",
                "tipoProduto", "PERFUMARIA", "tipoReceita", prescription)).required("id").asLong();
        return ok("POST", "/farmacia-admin/estoque", shop, Map.of("produtoId", product,
                "preco", 10.07, "quantidade", units)).required("id").asLong();
    }

    private int stock(long id) {
        return sql.queryForObject("select quantidade from estoque_lojista where id=?", Integer.class, id);
    }

    private int lines(long id) {
        return sql.queryForObject("select count(*) from itens_pedido where estoque_lojista_id=?", Integer.class, id);
    }

    private Map<String,Object> line(long id, Number count) {
        return Map.of("estoqueLojistaId", id, "quantidade", count);
    }

    private Map<String,Object> basket(long id, Number count) {
        return Map.of("enderecoId", address, "itens", List.of(line(id, count)));
    }

    private void race(String path, Object body) throws Exception {
        var barrier = new CyclicBarrier(2);
        Callable<Integer> action = () -> {
            barrier.await(5, TimeUnit.SECONDS);
            return send("POST", path, buyer, body).statusCode();
        };
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(action);
            var second = executor.submit(action);
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 409);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void lastUnitAndDoubleCancellation() throws Exception {
        long id = offer(1);
        race("/api/pedidos", basket(id, 1));
        assertThat(stock(id)).isZero();
        assertThat(lines(id)).isOne();
        long order = sql.queryForObject("select pedido_id from itens_pedido where estoque_lojista_id=?", Long.class, id);
        race("/api/pedidos/" + order + "/cancelar", null);
        assertThat(stock(id)).isOne();
        assertThat(ok("GET", "/pedidos/" + order, buyer, null).path("status").asText()).isEqualTo("CANCELADO");
    }

    @Test
    void failedSecondLineLeavesNoReservation() throws Exception {
        long one = offer(3), two = offer(1);
        var body = Map.of("enderecoId", address, "itens", List.of(line(one, 2), line(two, 2)));
        assertThat(send("POST", "/api/pedidos", buyer, body).statusCode()).isEqualTo(409);
        assertThat(stock(one)).isEqualTo(3);
        assertThat(stock(two)).isOne();
        assertThat(lines(one) + lines(two)).isZero();
    }

    @Test
    void immutablePriceAndStaleInventory() throws Exception {
        long id = offer(4);
        String path = "/farmacia-admin/estoque/" + id;
        long product = ok("GET", "/estoque/" + id, null, null).required("produtoId").asLong();
        var order = ok("POST", "/pedidos", buyer, basket(id, 3));
        assertThat(order.required("valorTotal").decimalValue()).isEqualByComparingTo("30.21");
        assertThat(stock(id)).isOne();
        for (var entry : Map.of(0, 409, 1, 200).entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
            var update = Map.of("produtoId", product, "preco", 11.01, "quantidade", 1, "version", entry.getKey());
            assertThat(send("PUT", "/api" + path, shop, update).statusCode()).isEqualTo(entry.getValue());
        }
        var saved = ok("GET", "/pedidos/" + order.required("id"), buyer, null);
        assertThat(saved.path("itens").get(0).required("precoUnitario").decimalValue()).isEqualByComparingTo("10.07");
        assertThat(saved.required("valorTotal").decimalValue()).isEqualByComparingTo("30.21");
    }

    @Test
    void onlyOwnerAndLegalTransitions() throws Exception {
        long id = offer(2);
        long order = ok("POST", "/pedidos", buyer, basket(id, 1)).required("id").asLong();
        String path = "/api/pedidos/" + order;
        assertThat(send("GET", path, null, null).statusCode()).isEqualTo(401);
        assertThat(send("GET", path, "invalid", null).statusCode()).isEqualTo(401);
        assertThat(send("POST", path + "/cancelar", other, null).statusCode()).isEqualTo(403);
        String merchant = "/farmacia-admin/pedidos/" + order;
        assertThat(send("PUT", "/api" + merchant + "/status", shop, Map.of("status", "CANCELADO")).statusCode()).isEqualTo(409);
        assertThat(send("POST", "/api/webhooks/pagamento", null, Map.of("pedidoId", order,
                "statusPagamento", "PAGO", "secretKey", "invalid")).statusCode()).isEqualTo(403);
        var paid = Map.of("pedidoId", order, "statusPagamento", "PAGO", "secretKey", System.getenv("WEBHOOK_SECRET"));
        ok("POST", "/webhooks/pagamento", null, paid);
        ok("POST", "/webhooks/pagamento", null, paid);
        assertThat(stock(id)).isOne();
        ok("POST", merchant + "/recusar", shop, Map.of("justificativa", "Teste"));
        assertThat(send("POST", path + "/cancelar", buyer, null).statusCode()).isEqualTo(409);
        assertThat(stock(id)).isEqualTo(2);
        assertThat(ok("GET", "/pedidos/" + order, buyer, null).required("status").asText()).isEqualTo("RECUSADO");
    }

    @Test
    void invalidInputAndDisabledOffer() throws Exception {
        long id = offer(4);
        for (Number n : List.of(-1, 0, 1.5)) {
            assertThat(send("POST", "/api/pedidos", buyer, basket(id, n)).statusCode()).isEqualTo(400);
        }
        var duplicate = Map.of("enderecoId", address, "itens", List.of(line(id, 1), line(id, 1)));
        assertThat(send("POST", "/api/pedidos", buyer, duplicate).statusCode()).isEqualTo(409);
        ok("POST", "/farmacia-admin/estoque/" + id + "/desativar", shop, null);
        assertThat(send("POST", "/api/pedidos", buyer, basket(id, 1)).statusCode()).isEqualTo(409);
        assertThat(stock(id)).isEqualTo(4);
        assertThat(lines(id)).isZero();
    }

    @Test
    void contract() throws Exception {
        var schema = mapper.readTree(send("GET", "/v3/api-docs", null, null).body());
        assertThat(schema.required("paths").required("/api/pedidos").has("post")).isTrue();
        assertThat(schema.at("/components/securitySchemes/bearer/scheme").asText()).isEqualTo("bearer");
    }

    @Autowired org.springframework.transaction.support.TransactionTemplate transaction;
    @Autowired org.springframework.security.core.userdetails.UserDetailsService users;
    @Autowired ucb.app.esculapy.service.PedidoService orders;
    @Autowired jakarta.persistence.EntityManager em;

    @Test
    void flushedChangesRollBackTogether() throws Exception {
        long id = offer(3);
        var request = mapper.convertValue(basket(id, 2), ucb.app.esculapy.dto.CriarPedidoRequest.class);
        var principal = users.loadUserByUsername("a" + suffix + "@example.invalid");
        var context = org.springframework.security.core.context.SecurityContextHolder.getContext();
        context.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
        var written = new java.util.concurrent.atomic.AtomicLong();
        try {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> transaction.executeWithoutResult(tx -> {
                written.set(orders.criarPedido(request).getId());
                em.flush();
                assertThat(stock(id)).isOne();
                assertThat(lines(id)).isOne();
                throw new IllegalStateException("simulated after flush");
            })).isInstanceOf(IllegalStateException.class).hasMessage("simulated after flush");
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        assertThat(stock(id)).isEqualTo(3);
        assertThat(lines(id)).isZero();
        assertThat(sql.queryForObject("select count(*) from pedidos where id=?", Integer.class, written.get())).isZero();
    }

    @Test
    void prescriptionCannotBeRejectedTwice() throws Exception {
        long id = offer(2, "BRANCA_SIMPLES");
        var order = ok("POST", "/pedidos", buyer, basket(id, 1));
        assertThat(order.required("status").asText()).isEqualTo("AGUARDANDO_RECEITA");
        long number = order.required("id").asLong();
        String email = "pharm" + suffix + "@example.invalid";
        ok("POST", "/farmacia-admin/farmaceuticos", shop, Map.of("nome", "Teste", "cpf", suffix,
                "crfP", suffix, "numeroCelular", "00000000000", "email", email, "senha", password));
        String pharmacist = ok("POST", "/auth/login", null, Map.of("email", email, "senha", password))
                .required("token").asText();
        String multipart = "--demo\r\nContent-Disposition: form-data; name=\"arquivo\"; filename=\"test.pdf\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n%PDF-demo\r\n--demo--\r\n";
        var upload = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/pedidos/" + number + "/receita"))
                .header("Authorization", "Bearer " + buyer)
                .header("Content-Type", "multipart/form-data; boundary=demo")
                .POST(HttpRequest.BodyPublishers.ofString(multipart)).build();
        assertThat(http.send(upload, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);
        assertThat(send("POST", "/api/pedidos/" + number + "/pagar", buyer, null).statusCode()).isEqualTo(409);
        String path = "/farmaceutico/pedidos/" + number + "/receita/rejeitar";
        var reason = Map.of("justificativa", "Simulação");
        ok("POST", path, pharmacist, reason);
        assertThat(send("POST", "/api" + path, pharmacist, reason).statusCode()).isEqualTo(409);
        assertThat(stock(id)).isEqualTo(2);
        assertThat(ok("GET", "/pedidos/" + number, buyer, null).required("status").asText()).isEqualTo("CANCELADO");
    }
}
