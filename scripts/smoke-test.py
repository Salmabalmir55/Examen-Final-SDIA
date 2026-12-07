#!/usr/bin/env python3
"""Scenario de bout en bout via la passerelle (http://localhost:8888 par defaut).

Verifie la securite (JWT, roles) puis les regles metier sur le systeme reellement demarre : RIB,
montant > 100 DH, solde, beneficiaire inconnu, virement instantane, transitions d'etat, Event Store.
Usage : python scripts/smoke-test.py [url_passerelle]
"""
import json
import sys
import time
import urllib.error
import urllib.request

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8888"
VALID_RIB = "007780000123456789012396"
SOURCE_RIB = "011780009876543210123485"
results = []
TOKEN = None
sys.stdout.reconfigure(encoding="utf-8")


def call(method, path, body=None, token="default"):
    token = TOKEN if token == "default" else token
    headers = {"Content-Type": "application/json; charset=utf-8"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return r.status, json.loads(r.read() or b"null")
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"null")


def check(name, condition, detail=""):
    results.append(condition)
    print(f"[{'OK' if condition else 'ECHEC'}] {name} {detail}")


def wait_for(path, predicate, timeout=20):
    end = time.time() + timeout
    while time.time() < end:
        status, body = call("GET", path)
        if status == 200 and predicate(body):
            return body
        time.sleep(0.5)
    return None


# --- Securite ---
s, _ = call("GET", "/api/beneficiaries", token=None)
check("Acces sans jeton refuse", s == 401, f"-> {s}")
s, b = call("POST", "/api/auth/login", {"username": "admin", "password": "faux"}, token=None)
check("Mauvais mot de passe refuse", s == 401, f"-> {s} {b}")
s, b = call("POST", "/api/auth/login", {"username": "client", "password": "client123"}, token=None)
check("Connexion du client", s == 200 and b["roles"] == ["USER"], f"-> {s}")
client_token = b["token"]
s, _ = call("GET", "/api/transfers", token=client_token)
check("Client : consultation autorisee", s == 200, f"-> {s}")
s, _ = call("POST", "/api/beneficiaries", {"firstName": "A", "lastName": "B", "rib": VALID_RIB, "type": "PHYSICAL"}, token=client_token)
check("Client : creation de beneficiaire interdite", s == 403, f"-> {s}")
s, _ = call("GET", "/api/transfers", token=client_token[:-2] + "xx")
check("Jeton falsifie refuse", s == 401, f"-> {s}")
s, b = call("POST", "/api/auth/login", {"username": "admin", "password": "admin123"}, token=None)
check("Connexion de l'administrateur", s == 200 and "ADMIN" in b["roles"], f"-> {s}")
TOKEN = b["token"]

# --- Regles metier (administrateur) ---
s, b = call("POST", "/api/beneficiaries", {"firstName": "Test", "lastName": "Smoke", "rib": VALID_RIB, "type": "PHYSICAL"})
check("Creation d'un beneficiaire valide", s == 201, f"-> {s}")
bid = b["id"]
check("Projection du beneficiaire", wait_for(f"/api/beneficiaries/{bid}", lambda x: x["rib"] == VALID_RIB) is not None)

s, b = call("POST", "/api/beneficiaries", {"firstName": "X", "lastName": "Y", "rib": VALID_RIB[:-1] + "7", "type": "LEGAL"})
check("RIB avec cle invalide refuse", s == 400, f"-> {s} {b}")

s, b = call("POST", "/api/transfers", {"beneficiaryId": bid, "sourceRib": SOURCE_RIB, "amount": 100, "type": "NORMAL"})
check("Montant de 100 DH refuse", s == 400, f"-> {s} {b}")

s, b = call("POST", "/api/transfers", {"beneficiaryId": bid, "sourceRib": SOURCE_RIB, "amount": 25000, "type": "NORMAL"})
check("Solde insuffisant refuse", s == 400, f"-> {s} {b}")

s, b = call("POST", "/api/transfers", {"beneficiaryId": "inconnu", "sourceRib": SOURCE_RIB, "amount": 500, "type": "NORMAL"})
check("Beneficiaire inconnu refuse (requete Axon inter-services)", s == 400, f"-> {s} {b}")

s, b = call("POST", "/api/transfers", {"beneficiaryId": bid, "sourceRib": SOURCE_RIB, "amount": 1250.5, "description": "Smoke", "type": "NORMAL"})
check("Virement normal cree", s == 201, f"-> {s}")
tid = b["id"]
check("Virement normal en attente", wait_for(f"/api/transfers/{tid}", lambda x: x["status"] == "PENDING") is not None)

s, b = call("POST", "/api/transfers", {"beneficiaryId": bid, "sourceRib": SOURCE_RIB, "amount": 300, "type": "INSTANT"})
iid = b["id"]
check("Virement instantane execute immediatement", wait_for(f"/api/transfers/{iid}", lambda x: x["status"] == "EXECUTED") is not None)

s, _ = call("PATCH", f"/api/transfers/{tid}/status", {"status": "EXECUTED"}, token=client_token)
check("Client : changement d'etat interdit", s == 403, f"-> {s}")
s, b = call("PATCH", f"/api/transfers/{tid}/status", {"status": "EXECUTED"})
check("Transition PENDING -> EXECUTED", s == 200, f"-> {s}")
s, b = call("PATCH", f"/api/transfers/{tid}/status", {"status": "CANCELED"})
check("Transition EXECUTED -> CANCELED refusee", s == 400, f"-> {s} {b}")

s, events = call("GET", f"/api/transfers/{tid}/events")
check("Event Store : creation puis changement d'etat", [e["type"] for e in events] == ["TransferCreatedEvent", "TransferStatusChangedEvent"])

s, b = call("DELETE", f"/api/beneficiaries/{bid}")
check("Suppression du beneficiaire de test", s == 200, f"-> {s}")

print(f"\n{sum(results)}/{len(results)} verifications reussies")
sys.exit(0 if all(results) else 1)
