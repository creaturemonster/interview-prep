#!/usr/bin/env python3
"""Mint an HS256 token for the practice transaction-service.

usage: mint-token.py <merchant_id> [scope ...]
The secret is read from the JWT_SECRET environment variable; there is no in-repo default.
"""
import base64, hashlib, hmac, json, os, sys

SECRET = os.environ.get("JWT_SECRET", "").encode()
if not SECRET:
    raise SystemExit("JWT_SECRET is not set: export JWT_SECRET with the signing secret first (no in-repo default).")

def b64(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode()

merchant = sys.argv[1] if len(sys.argv) > 1 else "merchant-a"
scopes = sys.argv[2:] or ["transactions:read", "transactions:write"]
header = b64(json.dumps({"alg": "HS256", "typ": "JWT"}, separators=(",", ":")).encode())
claims = b64(json.dumps({"iss": os.environ.get("JWT_ISSUER", "practice-idp"), "aud": os.environ.get("JWT_AUDIENCE", "transaction-service"), "sub": merchant + "-api", "merchant_id": merchant,
                         "scope": " ".join(scopes)}, separators=(",", ":")).encode())
sig = b64(hmac.new(SECRET, f"{header}.{claims}".encode(), hashlib.sha256).digest())
print(f"{header}.{claims}.{sig}")
