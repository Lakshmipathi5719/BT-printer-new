# BT Printer - Windows Receiver and Print Bridge

The Windows receiver listens for Bluetooth Classic RFCOMM/SPP using the same standard UUID as the Android app:

`00001101-0000-1000-8000-00805F9B34FB`

## Current features

- Starts an RFCOMM/SPP service on the Windows PC.
- Receives the Android app's 4-byte big-endian length header and file bytes.
- Accepts PDF, JPG, and PNG files up to 25 MiB.
- Checks file signatures before saving.
- Saves files in **Documents\\BTPrinter\\Received**.
- Asks before printing each received file (type **Y** to print).
- Sends PDFs to the Windows default printer using SumatraPDF command-line printing.
- Sends JPG/PNG images to the Windows default printer using Windows printing APIs.
- Fits images/PDF pages to the printable page area.

## Requirements

- Windows 10 or Windows 11.
- Bluetooth adapter and Windows driver that support Bluetooth Classic RFCOMM server mode.
- Phone paired with the PC.
- .NET 8 SDK to build from source (or use the packaged release when available).
- **SumatraPDF installed once** for PDF printing. The receiver checks common installation folders. JPG/PNG printing uses Windows printing APIs and does not need SumatraPDF.
- Set **Brother HL-B2100DB** as the Windows default printer before printing.

Pairing alone does not guarantee that the Bluetooth driver can host an RFCOMM service. Some adapters/drivers may not support server mode.

## Build

From this folder, run:

```powershell
dotnet restore
dotnet build -c Release
dotnet run -c Release
```

Keep the receiver window open. In the Android app, select the paired PC, choose a PDF/JPG/PNG file, and tap **Send to PC**. After the file is received, type **Y** in the receiver window to send it to the default printer, or any other key/Enter to save without printing.

Received files are saved under:

```
%USERPROFILE%\\Documents\\BTPrinter\\Received
```

## Printing status

A successful print command means the print component accepted/submitted the job. It does **not** prove that paper physically came out. Check the Windows printer queue and the printer itself. The Brother HL-B2100DB is monochrome.

The receiver asks before each print to prevent unexpected paper use. This first protocol version does not yet include a transfer acknowledgement or cryptographic file-integrity check.
