"""Prepare the existing Gradle signing inputs without printing secret values."""

import base64
import binascii
import os
import sys
from pathlib import Path


def property_value(value: str) -> str:
    # Java Properties.load(InputStream) reads Latin-1. Escape UTF-16 code units
    # to also preserve spaces, backslashes, separators, and line breaks.
    data = value.encode("utf-16-be")
    return "".join(f"\\u{int.from_bytes(data[index:index + 2], 'big'):04x}"
                   for index in range(0, len(data), 2))


def main() -> None:
    names = {"storePassword": "KEYSTORE_PASSWORD", "keyAlias": "KEY_ALIAS", "keyPassword": "KEY_PASSWORD"}
    if any(not os.environ.get(name) for name in (*names.values(), "KEYSTORE_BASE64")):
        sys.exit("One or more signing secrets are not configured")
    try:
        binary = base64.b64decode("".join(os.environ["KEYSTORE_BASE64"].split()), validate=True)
    except (ValueError, binascii.Error):
        sys.exit("Signing store is not valid base64")
    if not binary:
        sys.exit("Signing store is empty")

    os.umask(0o077)
    Path("keystore").mkdir(mode=0o700, exist_ok=True)
    with Path("keystore/kamiauth-release.jks").open("xb") as file:
        file.write(binary)
    with Path("keystore.properties").open("x", encoding="ascii") as file:
        file.write("storeFile=../keystore/kamiauth-release.jks\n")
        for key, name in names.items():
            file.write(f"{key}={property_value(os.environ[name])}\n")


if __name__ == "__main__":
    main()
