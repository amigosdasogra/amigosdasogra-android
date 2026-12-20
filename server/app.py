import base64
import hashlib
import hmac
import os
import re
import secrets
import sqlite3
import time
from contextlib import contextmanager
from typing import Optional

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

DB_PATH = os.environ.get("TV_API_DB", "tv-api.sqlite3")
ADMIN_TOKEN = os.environ.get("ADMIN_API_TOKEN", "")
CHALLENGE_TTL = 120
SESSION_TTL = 3600
MAC_RE = re.compile(r"^(?:[0-9A-F]{2}:){5}[0-9A-F]{2}$")
STATUSES = {"PENDING", "ACTIVE", "BLOCKED", "EXPIRED"}

app = FastAPI(title="Amigos da Sogra TV Authorization API", version="0.1.0")


@contextmanager
def db():
    conn = sqlite3.connect(DB_PATH, timeout=10)
    conn.row_factory = sqlite3.Row
    try:
        conn.execute("PRAGMA foreign_keys=ON")
        yield conn
        conn.commit()
    finally:
        conn.close()


def init_db():
    with db() as conn:
        conn.executescript("""
        CREATE TABLE IF NOT EXISTS devices (
            mac TEXT PRIMARY KEY,
            label TEXT NOT NULL DEFAULT '',
            public_key TEXT NOT NULL,
            status TEXT NOT NULL CHECK(status IN ('PENDING','ACTIVE','BLOCKED','EXPIRED')),
            expires_at INTEGER,
            created_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS challenges (
            challenge_id TEXT PRIMARY KEY,
            mac TEXT NOT NULL REFERENCES devices(mac) ON DELETE CASCADE,
            nonce BLOB NOT NULL,
            expires_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS sessions (
            token_hash TEXT PRIMARY KEY,
            mac TEXT NOT NULL REFERENCES devices(mac) ON DELETE CASCADE,
            expires_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS portals (
            portal_id TEXT PRIMARY KEY,
            name TEXT NOT NULL
        );
        CREATE TABLE IF NOT EXISTS device_portals (
            mac TEXT NOT NULL REFERENCES devices(mac) ON DELETE CASCADE,
            portal_id TEXT NOT NULL REFERENCES portals(portal_id) ON DELETE CASCADE,
            PRIMARY KEY(mac, portal_id)
        );
        """)


@app.on_event("startup")
def startup():
    init_db()


def validate_mac(mac: str) -> str:
    value = mac.strip().upper()
    if not MAC_RE.fullmatch(value):
        raise HTTPException(400, "MAC inválido")
    return value

def validate_public_key(public_key: str):
    try:
        key_bytes = base64.b64decode(public_key, validate=True)
        key = serialization.load_der_public_key(key_bytes)
        if not isinstance(key, rsa.RSAPublicKey) or key.key_size < 2048:
            raise ValueError("RSA 2048+ required")
        return key
    except Exception:
        raise HTTPException(400, "Chave pública RSA inválida")


def require_admin(authorization: Optional[str] = Header(default=None)):
    if not ADMIN_TOKEN:
        raise HTTPException(503, "ADMIN_API_TOKEN não configurado")
    expected = "Bearer " + ADMIN_TOKEN
    if authorization is None or not hmac.compare_digest(authorization, expected):
        raise HTTPException(401, "Não autorizado")


def get_active_device(conn, mac):
    row = conn.execute("SELECT * FROM devices WHERE mac=?", (mac,)).fetchone()
    if row is None:
        raise HTTPException(403, "Dispositivo não registado")
    if row["status"] != "ACTIVE":
        raise HTTPException(403, "Dispositivo não autorizado")
    if row["expires_at"] is not None and row["expires_at"] <= int(time.time()):
        conn.execute("UPDATE devices SET status='EXPIRED' WHERE mac=?", (mac,))
        raise HTTPException(403, "Autorização expirada")
    return row


class DeviceCreate(BaseModel):
    mac: str
    label: str = Field(default="", max_length=100)
    public_key: Optional[str] = None
    status: str = "PENDING"
    expires_at: Optional[int] = None


class DevicePatch(BaseModel):
    status: Optional[str] = None
    label: Optional[str] = Field(default=None, max_length=100)
    expires_at: Optional[int] = None


class ChallengeRequest(BaseModel):
    mac: str
    public_key: str


class LoginRequest(BaseModel):
    mac: str
    challenge_id: str
    signature: str


class PortalCreate(BaseModel):
    portal_id: str = Field(min_length=2, max_length=64, pattern=r"^[A-Za-z0-9_-]+$")
    name: str = Field(min_length=1, max_length=100)


class PortalAssignment(BaseModel):
    portal_ids: list[str] = Field(max_length=20)


@app.get("/health")
def health():
    return {"status": "ok", "service": "tv-authorization-api", "version": "0.1.0"}


@app.post("/admin/devices", dependencies=[Depends(require_admin)])
def create_device(body: DeviceCreate):
    mac = validate_mac(body.mac)
    status = body.status.upper()
    if status not in STATUSES:
        raise HTTPException(400, "Estado inválido")
    if body.public_key is not None:
        validate_public_key(body.public_key)
    with db() as conn:
        try:
            conn.execute(
                "INSERT INTO devices(mac,label,public_key,status,expires_at,created_at) VALUES(?,?,?,?,?,?)",
                (mac, body.label, body.public_key, status, body.expires_at, int(time.time())),
            )
        except sqlite3.IntegrityError:
            raise HTTPException(409, "MAC já registado")
    return {"mac": mac, "status": status}


@app.get("/admin/devices", dependencies=[Depends(require_admin)])
def list_devices():
    with db() as conn:
        rows = conn.execute(
            "SELECT mac,label,status,expires_at,created_at FROM devices ORDER BY created_at DESC"
        ).fetchall()
    return [dict(row) for row in rows]


@app.patch("/admin/devices/{mac}", dependencies=[Depends(require_admin)])
def update_device(mac: str, body: DevicePatch):
    mac = validate_mac(mac)
    fields, values = [], []
    if body.status is not None:
        status = body.status.upper()
        if status not in STATUSES:
            raise HTTPException(400, "Estado inválido")
        fields.append("status=?")
        values.append(status)
    if body.label is not None:
        fields.append("label=?")
        values.append(body.label)
    if body.expires_at is not None:
        fields.append("expires_at=?")
        values.append(body.expires_at)
    if not fields:
        raise HTTPException(400, "Sem alterações")
    with db() as conn:
        cur = conn.execute("UPDATE devices SET " + ",".join(fields) + " WHERE mac=?", values + [mac])
        if cur.rowcount == 0:
            raise HTTPException(404, "Dispositivo não encontrado")
        conn.execute("DELETE FROM sessions WHERE mac=?", (mac,))
    return {"mac": mac, "updated": True}


@app.post("/admin/portals", dependencies=[Depends(require_admin)])
def create_portal(body: PortalCreate):
    with db() as conn:
        try:
            conn.execute("INSERT INTO portals(portal_id,name) VALUES(?,?)",
                         (body.portal_id, body.name))
        except sqlite3.IntegrityError:
            raise HTTPException(409, "Referência de portal já existe")
    return {"portal_id": body.portal_id, "name": body.name}


@app.put("/admin/devices/{mac}/portals", dependencies=[Depends(require_admin)])
def assign_portals(mac: str, body: PortalAssignment):
    mac = validate_mac(mac)
    with db() as conn:
        if conn.execute("SELECT 1 FROM devices WHERE mac=?", (mac,)).fetchone() is None:
            raise HTTPException(404, "Dispositivo não encontrado")
        conn.execute("DELETE FROM device_portals WHERE mac=?", (mac,))
        for portal_id in body.portal_ids:
            if conn.execute("SELECT 1 FROM portals WHERE portal_id=?", (portal_id,)).fetchone() is None:
                raise HTTPException(400, "Referência de portal desconhecida: " + portal_id)
            conn.execute("INSERT INTO device_portals(mac,portal_id) VALUES(?,?)",
                         (mac, portal_id))
    return {"mac": mac, "portal_ids": body.portal_ids}


@app.post("/v1/device/challenge")
def issue_challenge(body: ChallengeRequest):
    mac = validate_mac(body.mac)
    with db() as conn:
        device = get_active_device(conn, mac)
        # The administrator registers only the MAC. On its first authorized
        # login, bind the device's Keystore public key atomically.
        validate_public_key(body.public_key)
        if device["public_key"] is None:
            cur = conn.execute(
                "UPDATE devices SET public_key=? WHERE mac=? AND public_key IS NULL AND status='ACTIVE'",
                (body.public_key, mac),
            )
            if cur.rowcount != 1:
                raise HTTPException(409, "Este MAC já foi associado a outro dispositivo")
        elif not hmac.compare_digest(device["public_key"], body.public_key):
            raise HTTPException(403, "Este MAC já está associado a outro dispositivo")
        challenge_id = secrets.token_urlsafe(24)
        nonce = secrets.token_bytes(32)
        expires = int(time.time()) + CHALLENGE_TTL
        conn.execute("DELETE FROM challenges WHERE expires_at < ?", (int(time.time()),))
        conn.execute("INSERT INTO challenges(challenge_id,mac,nonce,expires_at) VALUES(?,?,?,?)",
                     (challenge_id, mac, nonce, expires))
    return {
        "challenge_id": challenge_id,
        "nonce": base64.b64encode(nonce).decode("ascii"),
        "expires_in": CHALLENGE_TTL,
        "algorithm": "RSA-SHA256"
    }


@app.post("/v1/device/login")
def device_login(body: LoginRequest):
    mac = validate_mac(body.mac)
    with db() as conn:
        device = get_active_device(conn, mac)
        challenge = conn.execute(
            "SELECT * FROM challenges WHERE challenge_id=? AND mac=?",
            (body.challenge_id, mac),
        ).fetchone()
        if challenge is None or challenge["expires_at"] < int(time.time()):
            raise HTTPException(401, "Desafio inválido ou expirado")
        conn.execute("DELETE FROM challenges WHERE challenge_id=?", (body.challenge_id,))
        try:
            key = serialization.load_der_public_key(base64.b64decode(device["public_key"], validate=True))
            signature = base64.b64decode(body.signature, validate=True)
            key.verify(signature, challenge["nonce"], padding.PKCS1v15(), hashes.SHA256())
        except Exception:
            raise HTTPException(401, "Assinatura inválida")
        token = secrets.token_urlsafe(32)
        token_hash = hashlib.sha256(token.encode("utf-8")).hexdigest()
        expires = int(time.time()) + SESSION_TTL
        conn.execute("DELETE FROM sessions WHERE mac=?", (mac,))
        conn.execute("INSERT INTO sessions(token_hash,mac,expires_at) VALUES(?,?,?)",
                     (token_hash, mac, expires))
    return {"access_token": token, "token_type": "Bearer", "expires_in": SESSION_TTL}


def authenticated_device(authorization: Optional[str] = Header(default=None)):
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(401, "Sessão em falta")
    token = authorization[7:].strip()
    token_hash = hashlib.sha256(token.encode("utf-8")).hexdigest()
    with db() as conn:
        row = conn.execute(
            "SELECT s.mac,s.expires_at,d.status,d.expires_at AS device_expires "
            "FROM sessions s JOIN devices d ON d.mac=s.mac WHERE s.token_hash=?",
            (token_hash,),
        ).fetchone()
        if row is None or row["expires_at"] <= int(time.time()):
            raise HTTPException(401, "Sessão expirada")
        if row["status"] != "ACTIVE":
            raise HTTPException(403, "Dispositivo não autorizado")
        if row["device_expires"] is not None and row["device_expires"] <= int(time.time()):
            raise HTTPException(403, "Autorização expirada")
        return row["mac"]


@app.get("/v1/device/config")
def device_config(mac: str = Depends(authenticated_device)):
    with db() as conn:
        rows = conn.execute(
            "SELECT p.portal_id,p.name FROM portals p "
            "JOIN device_portals dp ON dp.portal_id=p.portal_id "
            "WHERE dp.mac=? ORDER BY p.name", (mac,)
        ).fetchall()
    return {"device_mac": mac, "portals": [dict(row) for row in rows]}


@app.post("/v1/device/logout")
def device_logout(mac: str = Depends(authenticated_device),
                  authorization: Optional[str] = Header(default=None)):
    token = authorization[7:].strip()
    token_hash = hashlib.sha256(token.encode("utf-8")).hexdigest()
    with db() as conn:
        conn.execute("DELETE FROM sessions WHERE token_hash=? AND mac=?", (token_hash, mac))
    return {"logged_out": True}
