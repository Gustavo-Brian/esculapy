"""Populate a new local Esculapy database using the public HTTP contract."""
import json
import os
from urllib.error import HTTPError
from urllib.request import Request, urlopen

BASE = f"http://127.0.0.1:{int(os.getenv('SERVER_PORT', '8080'))}/api"


def api(path, data=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    body = None if data is None else json.dumps(data).encode()
    try:
        with urlopen(Request(BASE + path, body, headers), timeout=30) as response:
            return json.load(response)["data"]
    except HTTPError as error:
        raise SystemExit(f"{path} returned {error.code}. Use a fresh demo database.") from None


def main():
    password = os.environ["DEMO_PASSWORD"]
    admin = api("/auth/login", {"email": os.environ["ADMIN_EMAIL"],
                                "senha": os.environ["ADMIN_PASSWORD"]})["token"]
    if api("/catalogo")["totalElements"]:
        raise SystemExit("Catalog is not empty. No demo products added.")
    shop = api("/auth/register/farmacia", {
        "email": "shop@example.invalid", "senha": password,
        "cnpj": "00000000000000", "crfJ": "DEMO", "razaoSocial": "Farmácia Horizonte",
        "nomeFantasia": "Farmácia Horizonte", "emailContato": "shop@example.invalid",
        "numeroCelularContato": "00000000000",
    })["token"]
    pending = api("/admin/farmacias?status=PENDENTE_APROVACAO", token=admin)["content"]
    shop_id = next(row["id"] for row in pending if row["cnpj"] == "00000000000000")
    api(f"/admin/farmacias/{shop_id}/aprovar", {}, admin)
    buyer = api("/auth/register/cliente", {
        "email": "demo@example.invalid", "nome": "Cliente Demo",
        "cpf": "00000000000", "senha": password,
    })["token"]
    api("/enderecos", {"cep": "00000000", "logradouro": "Rua Exemplo", "numero": "10",
                       "bairro": "Centro", "cidade": "Brasília", "estado": "DF", "tipo": "Casa"}, buyer)
    for i, (name, price, units, category) in enumerate([
        ("Protetor solar", 32.75, 8, "PERFUMARIA"), ("Gel de limpeza", 18.90, 4, "PERFUMARIA"),
        ("Termômetro digital", 24.50, 3, "EQUIPAMENTO"), ("Sabonete neutro", 5.25, 12, "PERFUMARIA"),
    ], 1):
        product = api("/admin/catalogo", {
            "nome": name, "ean": f"DEMO-{i}", "codigoRegistroMS": f"DEMO-{i}",
            "principioAtivo": "Exemplo", "laboratorio": "Horizonte", "tipoProduto": category,
            "descricao": "Produto de demonstração", "tipoReceita": "NAO_EXIGIDO",
        }, admin)
        api("/farmacia-admin/estoque", {"produtoId": product["id"], "quantidade": units,
                                       "preco": price}, shop)
    print("Created four offers and an address. Sign in as demo@example.invalid.")


if __name__ == "__main__":
    main()
