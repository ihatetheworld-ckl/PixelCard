"""Owned PC/SC reader + PixelCard foreground TEST card only. Never reads campus credentials.
Install pyscard separately; see HCE_TESTING.md. Does not write cards or authenticate sectors.
"""
import argparse
import secrets
from smartcard.System import readers


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--reader", required=True, help="Unique substring of your owned PC/SC reader's name")
    args = parser.parse_args()
    available = readers()
    selected = [reader for reader in available if args.reader.lower() in str(reader).lower()]
    if len(selected) != 1:
        raise SystemExit("Choose exactly one owned test reader. Available: " + ", ".join(map(str, available)))
    connection = selected[0].createConnection()
    try:
        connection.connect()
        aid = bytes.fromhex("F0504958454C4341524401")
        data, sw1, sw2 = connection.transmit(list(bytes.fromhex("00A40400") + bytes([len(aid)]) + aid))
        if (sw1, sw2) != (0x90, 0x00) or bytes(data) != b"PixelCard/1":
            raise SystemExit("PixelCard test card not selected. Stop; do not try other AIDs or credentials.")
        challenge = secrets.token_bytes(8)
        data, sw1, sw2 = connection.transmit(list(bytes.fromhex("8010000008") + challenge))
        if (sw1, sw2) != (0x90, 0x00) or bytes(data) != challenge:
            raise SystemExit("Test challenge did not match.")
        print("PASS: PixelCard ISO-DEP/APDU test exchange. This does not verify UID or campus-card emulation.")
    finally:
        connection.disconnect()


if __name__ == "__main__":
    main()
