# Esculapy

In this local pharmacy marketplace demo, a customer chooses an offer, reserves two units and cancels the order. The pharmacy gets both units back once, even if two cancellation requests arrive together. Use synthetic data only. All payments are simulated.

| Browse offers | Review the cart | Reserve two units | Cancel the order |
|:--:|:--:|:--:|:--:|
| ![Four offers in the Android catalog](docs/android/catalog.png) | ![Two units at R$32.75 each, delivered to a demo address](docs/android/cart.png) | ![Order 1 awaiting payment for R$65.50](docs/android/order.png) | ![The same order marked Cancelado](docs/android/cancel.png) |

Android 14 emulator, Expo Go 54.0.8, December 2026. The Portuguese interface uses the sample data below. Open any screenshot for full size.

## Project Background

**Equipe Esculapi at Universidade Católica de Brasília (UCB)** developed this pharmacy marketplace as a group project. The December 2026 portfolio revision focused on the Expo checkout and the Spring Boot order lifecycle, with MySQL tests for simultaneous purchases and cancellations. The original design, brand and academic work belong to the team. The [commit history](https://github.com/Gustavo-Brian/esculapy/commits/main/) records individual changes.

## Run locally

Use Bash, JDK 21 (Java 17 target), MySQL 8.4, Python 3.10+, OpenSSL, Node 24 and npm 11. The Maven 3.9.12 wrapper downloads Maven. For the mobile walkthrough use an Android emulator, ADB and [Expo Go for SDK 54](https://expo.dev/go?sdkVersion=54&platform=android&device=false). Start both terminals at the repository root.

### 1. Create an empty database

Use a disposable MySQL instance on loopback, with UTC as the session time zone. Run this SQL once as its local administrator. MySQL returns a generated password for each account. Keep them private for the prompts below.

```sql
CREATE DATABASE esculapy CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE esc_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'market'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD;
CREATE USER 'tester'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD;
GRANT ALL ON esculapy.* TO 'market'@'127.0.0.1';
GRANT ALL ON esc_test.* TO 'tester'@'127.0.0.1';
```

Flyway creates the [initial schema](backend/src/main/resources/db/migration/V1__marketplace.sql). Hibernate validates it on startup. Existing pre-Flyway schemas require a separate migration plan. Keep backups and use a new schema for this demo. The accounts need DDL rights within their own schemas for migrations.

### 2. Start the API and create sample offers

In terminal A, keep these variables in the same shell. Use the password generated for `market`.

```bash
export DB_URL='jdbc:mysql://127.0.0.1:3306/esculapy?connectionTimeZone=UTC' DB_USER=market
read -rsp 'Database password: ' DB_PASSWORD && echo
export DB_PASSWORD SERVER_PORT=8080 ADMIN_EMAIL=admin@example.invalid
export ADMIN_PASSWORD="$(openssl rand -hex 24)" DEMO_PASSWORD="$(openssl rand -hex 12)"
export JWT_SECRET="$(openssl rand -hex 32)" WEBHOOK_SECRET="$(openssl rand -hex 32)"
(cd backend && ./mvnw -B -ntp clean package -DskipTests)
java -jar backend/target/esculapy-0.0.1-SNAPSHOT.jar &
api_pid=$!
```

Wait for `Started EsculapyApplication` and check the [OpenAPI JSON](http://127.0.0.1:8080/v3/api-docs). Then run once on a fresh database.

```bash
python3 scripts/demo.py
```

The script registers a shop and a buyer, approves the shop, creates a delivery address and publishes four offers via HTTP. Keep `DEMO_PASSWORD` in a private password manager for the two synthetic accounts. Running the script against a populated catalog stops before adding offers. If setup fails halfway, use a fresh demo database.

The API reads the JDBC settings and both independent secrets (at least 32 characters each) at startup. `ADMIN_EMAIL` and `ADMIN_PASSWORD` bootstrap the first user only. Changing them later does not change the saved password. Keep the originals for the sample script and tests. `DEMO_PASSWORD` is used by the script. Keep all secrets out of Expo, source control and shared logs.

### 3. Open the Android app

In terminal B, with one emulator running, forward both local ports. Only the API URL goes into the JavaScript bundle. Adjust both ends if you change the port.

```bash
cd frontend
npm ci --ignore-scripts
export EXPO_PUBLIC_API_URL=http://127.0.0.1:8080/api
adb reverse tcp:8080 tcp:8080
adb reverse tcp:8081 tcp:8081
EXPO_OFFLINE=1 npm start -- --localhost --port 8081 --max-workers 2
```

Open `exp://127.0.0.1:8081` in Expo Go. You can also run `adb shell am start -a android.intent.action.VIEW -d exp://127.0.0.1:8081 host.exp.exponent` in another terminal.

1. Select **Entrar** and sign in as `demo@example.invalid` with your generated `DEMO_PASSWORD`.
2. Under **Todos os Produtos**, open **Ver Todos**, add **Protetor solar**, choose two units and go to **Carrinho**.
3. Use the saved address and **Confirmar pedido**. **Meus Pedidos** shows **Aguardando Pagamento** with a total of R$65.50.
4. Select **Cancelar pedido** and confirm. Expect **Cancelado**. Check stock before ordering, after checkout and after cancellation.

```sql
SELECT e.quantidade, e.version FROM esculapy.estoque_lojista e
JOIN esculapy.produtos_catalogo p ON p.id = e.produto_id WHERE p.ean = 'DEMO-1';
-- On a fresh run: (8, 0) -> (6, 1) -> (8, 2)
```

If offers fail to load, check the two port forwards and retry. After a timeout during checkout, look up your orders before submitting again. To stop, press Ctrl+C in Metro, remove the two mappings with `adb reverse --remove tcp:8080` and `adb reverse --remove tcp:8081`, then run `kill "$api_pid"` in A. Stop the disposable database when done. Restarting the API with the same database keeps existing orders. Uploaded test documents live in `uploads/` under the API working directory. Retire the isolated storage and emulator data with the demo.

## How orders work

[Expo screens](frontend/features) call [HTTP adapters](frontend/src/servicos) that unwrap `data`. The API validates the caller and resource ownership. [PedidoService](backend/src/main/java/ucb/app/esculapy/service/PedidoService.java) uses the current offer price, records the unit price and computes the total with `BigDecimal`. One order belongs to one pharmacy. Order lines and stock changes commit together.

- `POST /api/auth/login` accepts `{"email":"demo@example.invalid","senha":"<DEMO_PASSWORD>"}`. Use `data.token` as a bearer token. Sessions live in memory. Sign-out clears local credentials. Issued JWTs expire after 30 minutes.
- `POST /api/pedidos` accepts `{"enderecoId":1,"itens":[{"estoqueLojistaId":1,"quantidade":2}]}`. Use actual IDs from your database. A successful response contains `data.id`, `data.valorTotal`, `data.status` and `data.itens`. This operation is **not idempotent**.
- `GET /api/pedidos/meus-pedidos?page=0&size=20&sort=id,desc` returns a Spring page under `data`. The app shows the first page. `POST /api/pedidos/{id}/cancelar` restores stock only for an eligible order. Repeating a cancellation returns 409.
- Stock and order versions detect concurrent writes. A pharmacy must send the latest `version` with a stock update. On 409, reload the order or offer and check its state. Invalid input returns 400, missing or invalid credentials 401, forbidden access 403 and missing resources 404.
- Prescription orders require an attachment and pharmacist approval before payment. Only a local test sender should call `POST /api/webhooks/pagamento` with `pedidoId`, `statusPagamento` set to `PAGO` and the server-side `secretKey`. A valid event advances an eligible order once. The pharmacy can accept or decline it. Declining releases the reservation. No money changes hands.

## Verify

In A, retain the generated admin and signing settings. Use the password for `tester` and a dedicated test database. Integration tests create records.

```bash
export TEST_DB_URL='jdbc:mysql://127.0.0.1:3306/esc_test?connectionTimeZone=UTC' TEST_DB_USER=tester
read -rsp 'Test database password: ' TEST_DB_PASSWORD && echo
export TEST_DB_PASSWORD
(cd backend && ./mvnw -B -ntp -DfailIfNoTests=true clean verify dependency:analyze-duplicate \
  com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:check -Dspotbugs.threshold=High)
```

In `frontend/` after installation, run the same checks as [GitHub Actions](.github/workflows/verify.yml).

```bash
npm audit --audit-level=high
npm run check
npm run lint
npm test -- --runInBand
npm run export
```

[MarketplaceIT](backend/src/test/java/ucb/app/esculapy/MarketplaceIT.java) races two HTTP requests for the last unit, races two cancellations and verifies rollback after flushing a partial transaction to MySQL. Jest covers components, helpers and service contracts. Some older tests use local examples. Archived Detox scenarios are reference material. Android export produces a JavaScript bundle and assets. The native walkthrough above was run separately in Expo Go.

## Scope and credits

The verified path uses synthetic users and no camera, location or media access. Other academic screens include placeholders and local data. Password recovery does not deliver email. No iOS, physical device, browser or standalone release build is claimed. This is a local portfolio demonstration with no production, medical or payment service.

Original collective credit goes to **Equipe Esculapi, Universidade Católica de Brasília**. The repository retains the project's historic spelling in package identifiers. No open-source license is granted for this project. Third-party terms remain in effect, including the [Space Mono font notice](frontend/assets/fonts/OFL.txt).
