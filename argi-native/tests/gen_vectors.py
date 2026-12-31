#!/usr/bin/env python3
"""Genera vectores de prueba para la capa nativa usando implementaciones de referencia."""
import hashlib, hmac, os, sys
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey
from cryptography.hazmat.primitives import serialization

def hkdf(ikm, salt, info, length):
    prk = hmac.new(salt if salt else b"\x00" * 32, ikm, hashlib.sha256).digest()
    out, block, counter = b"", b"", 1
    while len(out) < length:
        block = hmac.new(prk, block + info + bytes([counter]), hashlib.sha256).digest()
        out += block
        counter += 1
    return out[:length]

lines = []
random = os.urandom
for data in [b"", b"abc", b"a" * 55, b"a" * 56, b"a" * 63, b"a" * 64, b"a" * 65,
             random(1), random(31), random(100), random(1000), bytes(range(256))]:
    lines.append("sha256|%s|%s" % (data.hex(), hashlib.sha256(data).hexdigest()))
for key, data in [(b"k", b"m"), (random(20), random(50)), (random(64), random(64)),
                  (random(65), random(10)), (random(100), b"")]:
    lines.append("hmac|%s|%s|%s" % (key.hex(), data.hex(), hmac.new(key, data, hashlib.sha256).hexdigest()))
for ikm, salt, info, length in [(random(32), random(16), b"argi", 64), (random(10), b"", b"x", 32),
                                (random(80), random(64), b"argi-guard-v1", 100)]:
    lines.append("hkdf|%s|%s|%s|%d|%s" % (ikm.hex(), salt.hex(), info.hex(), length,
                                          hkdf(ikm, salt, info, length).hex()))
for _ in range(6):
    sk = Ed25519PrivateKey.generate()
    pk = sk.public_key().public_bytes(serialization.Encoding.Raw, serialization.PublicFormat.Raw)
    msg = random(8 + (_ * 7))
    sig = sk.sign(msg)
    lines.append("ed25519|%s|%s|%s|1" % (pk.hex(), msg.hex(), sig.hex()))
    bad = bytearray(msg) if msg else bytearray(b"x")
    bad[0] ^= 1
    lines.append("ed25519|%s|%s|%s|0" % (pk.hex(), bytes(bad).hex(), sig.hex()))
    badsig = bytearray(sig); badsig[10] ^= 0x40
    lines.append("ed25519|%s|%s|%s|0" % (pk.hex(), msg.hex(), bytes(badsig).hex()))

with open(sys.argv[1] if len(sys.argv) > 1 else "vectors.txt", "w") as f:
    f.write("\n".join(lines) + "\n")
print("vectores:", len(lines))
