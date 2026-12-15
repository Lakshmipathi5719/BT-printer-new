# Transfer protocol v1

Transport: Bluetooth Classic RFCOMM Serial Port Profile (SPP), standard UUID `00001101-0000-1000-8000-00805F9B34FB`.

Frame:
- 4-byte unsigned big-endian payload length.
- Exactly that many payload bytes.
- Current Android app limit: 25 MiB.

The initial protocol intentionally transfers the original file bytes. Filename/MIME metadata, integrity hash, acknowledgements, resumable transfer, and secure pairing confirmation are planned before a stable release. Use only with a trusted paired PC.
