# BT Printer - Windows Receiver

Windows Forms Bluetooth Classic RFCOMM/SPP receiver for the Android BT Printer app.

## Behaviour

- Click **RUN RECEIVER** once; keep the window open.
- Receives the mobile file using the SPP UUID `00001101-0000-1000-8000-00805F9B34FB`.
- Automatically saves every accepted file in the package root's **Received Files** folder (one level above the Windows-Receiver folder).
- Automatically submits the saved file to the Windows default printer. No per-file confirmation dialog is shown.
- If printing fails, the original received file remains saved and the error is written to the receiver log and print history.
- **OPEN RECEIVED FILES** opens the saved files folder; **OPEN PRINT HISTORY** opens PrintHistory.csv.

## Print support

PDF uses SumatraPDF. JPG/JPEG/PNG/BMP/GIF use the Windows printing API. Office/OpenDocument, HTML/XML and text formats are converted to PDF using LibreOffice and then printed.

Install SumatraPDF for PDF printing and LibreOffice for the document formats that require conversion. Set the installed Brother HL-B2100DB Windows driver/printer as the Windows default printer. The receiver does not install printer drivers.

## Build

```powershell
dotnet restore
dotnet build -c Release
dotnet run -c Release
```

For the packaged layout, keep `Windows-Receiver` beside `Received Files` inside the extracted project folder. The receiver uses the package root for saved files.

## Requirements and limits

Windows 10/11, .NET 8, paired phone, Bluetooth adapter/driver supporting RFCOMM server mode, maximum file size 25 MiB. Supported extensions are PDF, JPG, JPEG, PNG, BMP, GIF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, RTF, CSV, ODT, ODS, ODP, HTML, HTM and XML.

A print job being submitted is not proof that paper physically printed. Check the Windows queue and printer. Bluetooth pairing alone does not guarantee RFCOMM server support.
