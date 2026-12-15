# BT Printer Project

Offline Android-to-Windows Bluetooth printing. The phone sends a supported file; the Windows receiver automatically saves it in the package's **Received Files** folder and submits it to the Windows default printer without asking for confirmation on the PC.

## One-folder package layout

```
BT-Printer-Project/
├── APK/
│   └── BTPrinter.apk
├── Windows-Receiver/
│   └── BTPrinterReceiver.exe
├── Received Files/
└── README-FIRST.txt
```

## Use

1. Pair the Android phone and Windows PC in Bluetooth settings.
2. Extract the full package to a writable location on Windows.
3. Open `Windows-Receiver/BTPrinterReceiver.exe` and click **RUN RECEIVER** once. Keep it open.
4. In the Android app, choose the paired PC, select a supported file, and tap **Send to PC**.
5. The receiver saves the original file under `Received Files`, then automatically submits it to the Windows default printer.
6. Use **OPEN RECEIVED FILES** or **OPEN PRINT HISTORY** in the receiver to retrieve files and view print status.

## Requirements

- Windows 10/11 PC with a Bluetooth adapter/driver supporting Bluetooth Classic RFCOMM server mode. Pairing alone does not guarantee this capability.
- Brother HL-B2100DB driver installed separately, USB-connected printer, and Brother set as Windows default printer.
- SumatraPDF for PDF printing.
- LibreOffice for supported Office/OpenDocument, HTML/XML and text document printing.
- Android phone paired to the PC. No Wi-Fi, router or Internet is needed for Bluetooth transfer after the app/software is installed.

## Supported file types

PDF, JPG, JPEG, PNG, BMP, GIF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, RTF, CSV, ODT, ODS, ODP, HTML, HTM and XML. Maximum file size: 25 MB. Actual rendering depends on the installed document software and file contents.

## Important

- Every accepted incoming file is saved before print submission. If printing fails, the saved file remains available for manual printing.
- Print history is stored in `Received Files/PrintHistory.csv`.
- A successful print submission does not prove paper physically printed. Check the Windows print queue and printer.
- The receiver must be started before the phone sends a file.
- Validate the Bluetooth receiver mode and physical printer on the target PC; a CI build cannot test local hardware.
