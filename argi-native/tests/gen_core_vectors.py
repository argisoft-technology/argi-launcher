#!/usr/bin/env python3
"""Vectores para las pruebas del nucleo: codigo de solicitud y claves de activacion."""
import hashlib
import hmac
import datetime
import sys
import os
import time

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", "herramientas"))
import generador_licencias as gen  # noqa: E402

ALFABETO = "23456789ABCDEFGHJKMNPQRSTVWXYZ"
PIMIENTA = "pimienta-de-prueba"
ANDROID_ID = "9774d56d682e549c"


def codigo_solicitud(android_id, pimienta):
    digest = hmac.new(pimienta.encode(), android_id.encode(), hashlib.sha256).digest()
    chars = []
    buffer = 0
    bits = 0
    for byte in digest:
        buffer = (buffer << 8) | byte
        bits += 8
        while bits >= 5 and len(chars) < 8:
            bits -= 5
            v = (buffer >> bits) & 0x1F
            if v < len(ALFABETO):
                chars.append(ALFABETO[v])
    return "".join(chars[:4]) + "-" + "".join(chars[4:8])


EPOCA_2020 = datetime.datetime(2020, 1, 1, tzinfo=datetime.timezone.utc)


def codigo_prueba(seed, codigo_dispositivo, dias, emitido=None):
    """Codigo de prueba, version 2, tal como lo emitira el generador de verdad.

    13 bytes: version(1) + codigo del telefono(8) + dias(1) + dia de emision(2) + banderas(1).
    Sobre eso, la firma Ed25519. En base32, en grupos de cuatro.
    """
    codigo = codigo_dispositivo.replace("-", "").upper()
    if len(codigo) != 8:
        raise ValueError("el codigo de solicitud debe tener 8 caracteres")
    emitido = emitido or datetime.datetime.now(datetime.timezone.utc)
    dia = int((emitido - EPOCA_2020).total_seconds() // 86400)
    payload = bytearray(13)
    payload[0] = 2
    payload[1:9] = codigo.encode("ascii")
    payload[9] = dias & 0xFF
    payload[10] = (dia >> 8) & 0xFF
    payload[11] = dia & 0xFF
    payload[12] = 0
    firma = gen.sign(seed, bytes(payload))
    return gen.agrupar(gen.base32_codificar(bytes(payload) + firma), 4)


def main():
    ahora = int(time.time() * 1000)
    ahora_dt = datetime.datetime.fromtimestamp(ahora / 1000, datetime.timezone.utc)
    seed = hashlib.sha256(b"semilla de prueba argi").digest()
    pub = gen.public_key(seed)
    code = codigo_solicitud(ANDROID_ID, PIMIENTA)
    otro = codigo_solicitud("otro-telefono", PIMIENTA)
    lines = [
        "pk=%s" % pub.hex().upper(),
        "code=%s" % code,
        "androidid=%s" % ANDROID_ID,
        "pepper=%s" % PIMIENTA,
        "license_perpetua=%s" % gen.crear_licencia(seed, code, perpetua=True),
        "ahora=%d" % ahora,
        "license_dias=%s" % gen.crear_licencia(seed, code, dias=365, perpetua=False, ahora=ahora_dt),
        "license_vencida=%s" % gen.crear_licencia(seed, code, dias=-1, perpetua=False, ahora=ahora_dt),
        "license_otro=%s" % gen.crear_licencia(seed, otro, perpetua=True, ahora=ahora_dt),
        "code_otro=%s" % otro,
        "prueba_pk=%s" % pub.hex().upper(),
        "prueba_7dias=%s" % codigo_prueba(seed, code, 7, ahora_dt),
        "prueba_1hora=%s" % codigo_prueba(seed, code, 0, ahora_dt),
        "prueba_otro=%s" % codigo_prueba(seed, otro, 7, ahora_dt),
        "prueba_vencida=%s" % codigo_prueba(seed, code, 7, ahora_dt - datetime.timedelta(days=30)),
        "prueba_3dias=%s" % codigo_prueba(seed, code, 7, ahora_dt - datetime.timedelta(days=3)),
        "prueba_91dias=%s" % codigo_prueba(seed, code, 91, ahora_dt),
        "prueba_otra_llave=%s" % codigo_prueba(hashlib.sha256(b"otra semilla").digest(), code, 7, ahora_dt),
    ]
    # Una licencia con la firma cambiada a mano: debe rechazarse.
    datos = bytearray(gen.base32_decodificar(gen.crear_licencia(seed, code, perpetua=True, ahora=ahora_dt)))
    datos[20] ^= 0x01
    lines.append("license_manipulada=%s" % gen.base32_codificar(bytes(datos)))
    # Una prueba con un byte cambiado a mano: debe rechazarse.
    datos = bytearray(gen.base32_decodificar(codigo_prueba(seed, code, 7, ahora_dt)))
    datos[20] ^= 0x01
    lines.append("prueba_manipulada=%s" % gen.base32_codificar(bytes(datos)))
    with open(sys.argv[1] if len(sys.argv) > 1 else "core_vectors.txt", "w") as f:
        f.write("\n".join(lines) + "\n")
    print("codigo de solicitud de prueba:", code, "| otro:", otro)


if __name__ == "__main__":
    main()
