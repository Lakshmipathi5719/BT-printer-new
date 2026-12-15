# Transfer protocol v2

Transport: Bluetooth Classic RFCOMM Serial Port Profile (SPP), standard UUID `00001101-0000-1000-8000-00805F9B34FB`.

Frame:
- 4-byte big-endian file length.
- 2-byte big-endian UTF-8 filename length.
- UTF-8 filename bytes (1–255 bytes).
- Exactly the declared number of original file payload bytes.
- Current Android app limit: 25 MiB.

Supported extensions: PDF, JPG/JPEG, PNG, BMP, GIF, DOC/DOCX, XLS/XLSX, PPT/PPTX, ODT/ODS/ODP, HTML, XML, TXT, RTF and CSV.

Use only with a trusted paired PC. A future version should add a checksum, receiver acknowledgement and resumable transfers.
