import base64
import os
import tempfile

from fastapi.testclient import TestClient
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.hazmat.primitives import hashes, serialization

TMP = tempfile.TemporaryDirectory()
os.environ["TV_API_DB"] = os.path.join(TMP.name, "test.sqlite3")
os.environ["ADMIN_API_TOKEN"] = "test-only-admin-token"

from app import app, init_db

init_db()
client = TestClient(app)
HEADERS = {"Authorization": "Bearer test-only-admin-token"}


def test_device_challenge_login_and_portal_assignment():
    private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    public_der = private_key.public_key().public_bytes(
        serialization.Encoding.DER,
        serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    public_b64 = base64.b64encode(public_der).decode("ascii")
    mac = "02:11:22:33:44:55"

    created = client.post("/admin/devices", headers=HEADERS, json={
        "mac": mac, "label": "Box de teste", "public_key": public_b64, "status": "ACTIVE"
    })
    assert created.status_code == 200

    portal = client.post("/admin/portals", headers=HEADERS, json={
        "portal_id": "portal_demo", "name": "Portal de demonstração"
    })
    assert portal.status_code == 200

    assigned = client.put(f"/admin/devices/{mac}/portals", headers=HEADERS, json={
        "portal_ids": ["portal_demo"]
    })
    assert assigned.status_code == 200

    challenge = client.post("/v1/device/challenge", json={
        "mac": mac, "public_key": public_b64
    })
    assert challenge.status_code == 200
    payload = challenge.json()
    nonce = base64.b64decode(payload["nonce"])

    signature = private_key.sign(nonce, padding.PKCS1v15(), hashes.SHA256())
    login = client.post("/v1/device/login", json={
        "mac": mac,
        "challenge_id": payload["challenge_id"],
        "signature": base64.b64encode(signature).decode("ascii"),
    })
    assert login.status_code == 200
    token = login.json()["access_token"]

    config = client.get("/v1/device/config", headers={"Authorization": f"Bearer {token}"})
    assert config.status_code == 200
    assert config.json()["portals"] == [
        {"portal_id": "portal_demo", "name": "Portal de demonstração"}
    ]
    assert "url" not in config.text.lower()
    assert "password" not in config.text.lower()

    replay = client.post("/v1/device/login", json={
        "mac": mac,
        "challenge_id": payload["challenge_id"],
        "signature": base64.b64encode(signature).decode("ascii"),
    })
    assert replay.status_code == 401


def test_blocked_device_cannot_request_challenge():
    private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    public_der = private_key.public_key().public_bytes(
        serialization.Encoding.DER,
        serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    public_b64 = base64.b64encode(public_der).decode("ascii")
    mac = "02:AA:BB:CC:DD:EE"
    created = client.post("/admin/devices", headers=HEADERS, json={
        "mac": mac, "label": "Bloqueado", "public_key": public_b64, "status": "BLOCKED"
    })
    assert created.status_code == 200
    response = client.post("/v1/device/challenge", json={"mac": mac, "public_key": public_b64})
    assert response.status_code == 403


def test_admin_registers_only_mac_and_first_device_claims_key():
    private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    public_der = private_key.public_key().public_bytes(
        serialization.Encoding.DER,
        serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    public_b64 = base64.b64encode(public_der).decode("ascii")
    mac = "02:22:33:44:55:66"

    created = client.post("/admin/devices", headers=HEADERS, json={
        "mac": mac, "label": "Box adicionada pelo administrador", "status": "ACTIVE"
    })
    assert created.status_code == 200

    challenge = client.post("/v1/device/challenge", json={
        "mac": mac, "public_key": public_b64
    })
    assert challenge.status_code == 200
    payload = challenge.json()
    nonce = base64.b64decode(payload["nonce"])
    signature = private_key.sign(nonce, padding.PKCS1v15(), hashes.SHA256())

    login = client.post("/v1/device/login", json={
        "mac": mac,
        "challenge_id": payload["challenge_id"],
        "signature": base64.b64encode(signature).decode("ascii"),
    })
    assert login.status_code == 200

    # A different device key cannot take over a MAC already bound.
    other_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    other_der = other_key.public_key().public_bytes(
        serialization.Encoding.DER,
        serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    other_b64 = base64.b64encode(other_der).decode("ascii")
    rejected = client.post("/v1/device/challenge", json={
        "mac": mac, "public_key": other_b64
    })
    assert rejected.status_code == 403
