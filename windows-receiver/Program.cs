using System.Buffers.Binary;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Printing;
using System.Windows.Forms;
using InTheHand.Net.Sockets;

namespace BTPrinter.WindowsReceiver;

internal static class Program
{
    [STAThread]
    private static void Main()
    {
        ApplicationConfiguration.Initialize();
        Application.Run(new ReceiverForm());
    }
}

internal sealed class ReceiverForm : Form
{
    private static readonly Guid SppUuid = Guid.Parse("00001101-0000-1000-8000-00805F9B34FB");
    private const int MaxFileBytes = 25 * 1024 * 1024;
    private readonly Button runButton = new() { Text = "RUN RECEIVER", Width = 180, Height = 48 };
    private readonly Button folderButton = new() { Text = "OPEN RECEIVED FILES", Width = 180, Height = 36 };
    private readonly Label statusLabel = new() { Text = "Status: Stopped", AutoSize = true };
    private readonly Label printerLabel = new() { Text = "Windows default printer: " + (new PrinterSettings().PrinterName), AutoSize = true };
    private readonly TextBox logBox = new() { Multiline = true, ReadOnly = true, ScrollBars = ScrollBars.Vertical, Dock = DockStyle.Fill };
    private BluetoothListener? listener;
    private volatile bool stopping;

    public ReceiverForm()
    {
        Text = "BT Printer - Windows Receiver";
        Width = 650;
        Height = 470;
        MinimumSize = new Size(560, 380);
        StartPosition = FormStartPosition.CenterScreen;

        var heading = new Label
        {
            Text = "BT PRINTER",
            Font = new Font("Segoe UI", 20, FontStyle.Bold),
            AutoSize = true,
            Padding = new Padding(0, 0, 0, 8)
        };
        var subtitle = new Label
        {
            Text = "Bluetooth phone-to-PC file transfer and printing",
            AutoSize = true
        };
        var top = new FlowLayoutPanel
        {
            Dock = DockStyle.Top,
            Height = 150,
            Padding = new Padding(18),
            FlowDirection = FlowDirection.TopDown,
            WrapContents = false
        };
        top.Controls.Add(heading);
        top.Controls.Add(subtitle);
        top.Controls.Add(statusLabel);
        top.Controls.Add(printerLabel);
        var buttons = new FlowLayoutPanel
        {
            Dock = DockStyle.Top,
            Height = 65,
            Padding = new Padding(18, 6, 18, 6)
        };
        buttons.Controls.Add(runButton);
        buttons.Controls.Add(folderButton);
        var historyButton = new Button { Text = "OPEN PRINT HISTORY", Width = 180, Height = 36 };
        buttons.Controls.Add(historyButton);
        historyButton.Click += (_, _) =>
        {
            string folder = ReceivedFolder();
            Directory.CreateDirectory(folder);
            string history = HistoryFile();
            if (!File.Exists(history)) File.WriteAllText(history, "Timestamp,FilePath,Event" + Environment.NewLine);
            Process.Start(new ProcessStartInfo(history) { UseShellExecute = true });
        };
        Controls.Add(logBox);
        Controls.Add(buttons);
        Controls.Add(top);

        runButton.Click += (_, _) =>
        {
            if (listener is null) StartReceiver();
            else StopReceiver();
        };
        folderButton.Click += (_, _) =>
        {
            string folder = ReceivedFolder();
            Directory.CreateDirectory(folder);
            Process.Start(new ProcessStartInfo("explorer.exe", folder) { UseShellExecute = true });
        };
        FormClosing += (_, _) => StopReceiver();
        Log("Ready. Pair your Android phone with this PC before starting.");
        Log("The PC Bluetooth adapter must support Bluetooth Classic RFCOMM server mode.");
    }

    private void StartReceiver()
    {
        try
        {
            listener = new BluetoothListener(SppUuid) { ServiceName = "BT Printer" };
            listener.Start();
            stopping = false;
            runButton.Text = "STOP RECEIVER";
            statusLabel.Text = "Status: Running - waiting for phone";
            Log("Receiver started. Keep this window open.");
            _ = Task.Run(ReceiveLoop);
        }
        catch (Exception ex)
        {
            listener = null;
            statusLabel.Text = "Status: Could not start";
            Log("Start error: " + ex.Message);
            MessageBox.Show(this, ex.Message, "BT Printer", MessageBoxButtons.OK, MessageBoxIcon.Error);
        }
    }

    private void StopReceiver()
    {
        stopping = true;
        try { listener?.Stop(); } catch { }
        listener = null;
        if (!IsDisposed)
        {
            runButton.Text = "RUN RECEIVER";
            statusLabel.Text = "Status: Stopped";
        }
        Log("Receiver stopped.");
    }

    private void ReceiveLoop()
    {
        while (!stopping)
        {
            BluetoothListener? active = listener;
            if (active is null) break;
            try
            {
                using var client = active.AcceptBluetoothClient();
                Log("Phone connected. Receiving file...");
                string savedPath = ReceiveOneFile(client);
                Log("Received and saved: " + savedPath);
                AppendHistory(savedPath, "RECEIVED - SAVED");
                if (ConfirmPrint(savedPath))
                {
                    try
                    {
                        string ext = Path.GetExtension(savedPath).ToLowerInvariant();
                        if (ext == ".pdf") PrintPdf(savedPath);
                        else if (new[] { ".jpg", ".jpeg", ".png", ".bmp", ".gif" }.Contains(ext)) PrintImage(savedPath);
                        else PrintOfficeOrText(savedPath);
                        Log("PRINT JOB SUBMITTED. Check the Windows print queue and printer.");
                        AppendHistory(savedPath, "PRINT - SUBMITTED");
                    }
                    catch (Exception ex)
                    {
                        Log("PRINT FAILED: " + ex.Message + " | File remains saved.");
                        AppendHistory(savedPath, "PRINT FAILED: " + ex.Message);
                        ShowError("The file was received, but printing failed.\\n\\n" + ex.Message + "\\n\\nThe file remains in Received Files.");
                    }
                }
                else
                {
                    Log("User chose not to print. File remains saved.");
                    AppendHistory(savedPath, "PRINT SKIPPED BY USER");
                }
                SetStatus("Status: Running - waiting for phone");
            }
            catch (Exception ex)
            {
                if (!stopping)
                {
                    Log("Receiver error: " + ex.Message);
                    SetStatus("Status: Running - check log");
                }
            }
        }
    }

    private void Log(string message)
    {
        if (IsDisposed || !IsHandleCreated) return;
        if (InvokeRequired) { BeginInvoke((Action)(() => Log(message))); return; }
        logBox.AppendText($"[{DateTime.Now:HH:mm:ss}] {message}{Environment.NewLine}");
    }

    private void SetStatus(string value)
    {
        if (IsDisposed || !IsHandleCreated) return;
        if (InvokeRequired) { BeginInvoke((Action)(() => SetStatus(value))); return; }
        statusLabel.Text = value;
    }

    private bool ConfirmPrint(string path)
    {
        if (IsDisposed || !IsHandleCreated) return false;
        if (InvokeRequired)
            return (bool)Invoke((Func<bool>)(() => ConfirmPrint(path)));

        string fileName = Path.GetFileName(path);
        return MessageBox.Show(
            this,
            $"File received successfully:\\n{fileName}\\n\\nDo you want to print this file now?\\n\\nChoose No to keep it saved without printing.",
            "BT Printer - Print confirmation",
            MessageBoxButtons.YesNo,
            MessageBoxIcon.Question,
            MessageBoxDefaultButton.Button2) == DialogResult.Yes;
    }

    private void ShowInfo(string message)
    {
        if (IsDisposed || !IsHandleCreated) return;
        Invoke((Action)(() => MessageBox.Show(this, message, "BT Printer", MessageBoxButtons.OK, MessageBoxIcon.Information)));
    }

    private void ShowError(string message)
    {
        if (IsDisposed || !IsHandleCreated) return;
        Invoke((Action)(() => MessageBox.Show(this, message, "BT Printer", MessageBoxButtons.OK, MessageBoxIcon.Error)));
    }

    // Packaged layout: Windows-Receiver\\BTPrinterReceiver.exe -> package root\\Received Files
    private static string ReceivedFolder()
    {
        string receiverDirectory = AppContext.BaseDirectory.TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar);
        DirectoryInfo? packageRoot = Directory.GetParent(receiverDirectory);
        string root = packageRoot?.FullName ?? receiverDirectory;
        return Path.Combine(root, "Received Files");
    }

    private static string HistoryFile() => Path.Combine(ReceivedFolder(), "PrintHistory.csv");

    private static void AppendHistory(string path, string eventName)
    {
        string folder = ReceivedFolder();
        Directory.CreateDirectory(folder);
        string csv = HistoryFile();
        if (!File.Exists(csv)) File.WriteAllText(csv, "Timestamp,FilePath,Event" + Environment.NewLine);
        static string Quote(string value) => "\"" + value.Replace("\"", "\"\"") + "\"";
        string line = Quote(DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss")) + "," +
                      Quote(path) + "," + Quote(eventName) + Environment.NewLine;
        lock (typeof(Program)) File.AppendAllText(csv, line);
    }


    private static string ReceiveOneFile(BluetoothClient client)
    {
        using var stream = client.GetStream();
        Span<byte> header = stackalloc byte[4];
        ReadExactly(stream, header);
        int length = BinaryPrimitives.ReadInt32BigEndian(header);
        if (length <= 0 || length > MaxFileBytes) throw new InvalidDataException("Invalid file size. Maximum supported size is 25 MB.");
        int hi = stream.ReadByte(), lo = stream.ReadByte();
        if (hi < 0 || lo < 0) throw new EndOfStreamException("Missing file name.");
        int nameLength = hi * 256 + lo;
        if (nameLength <= 0 || nameLength > 255) throw new InvalidDataException("Invalid file name.");
        byte[] nameBuffer = new byte[nameLength];
        ReadExactly(stream, nameBuffer);
        string originalName = System.Text.Encoding.UTF8.GetString(nameBuffer);
        string extension = Path.GetExtension(originalName).ToLowerInvariant();
        string[] allowed = { ".pdf", ".jpg", ".jpeg", ".png", ".bmp", ".gif", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".txt", ".rtf", ".csv", ".odt", ".ods", ".odp", ".html", ".htm", ".xml" };
        if (!allowed.Contains(extension)) throw new InvalidDataException("Unsupported file type.");
        byte[] firstBytes = new byte[Math.Min(length, 8)];
        ReadExactly(stream, firstBytes);
        string folder = ReceivedFolder();
        Directory.CreateDirectory(folder);
        string destination = Path.Combine(folder, $"Received_{DateTime.Now:yyyyMMdd_HHmmss}_{Guid.NewGuid():N}{extension}");
        string temporary = destination + ".part";
        try
        {
            using (var output = new FileStream(temporary, FileMode.CreateNew, FileAccess.Write, FileShare.None))
            {
                output.Write(firstBytes);
                CopyExactly(stream, output, length - firstBytes.Length);
                output.Flush(true);
            }
            File.Move(temporary, destination);
            return destination;
        }
        catch
        {
            if (File.Exists(temporary)) File.Delete(temporary);
            throw;
        }
    }

    private static void PrintPdf(string path)
    {
        string? exe = FindSumatraPdf();
        if (exe is null) throw new FileNotFoundException("SumatraPDF is not installed. Install it once to print PDF files.");
        using var process = new Process { StartInfo = new ProcessStartInfo { FileName = exe, UseShellExecute = false, CreateNoWindow = true } };
        foreach (string arg in new[] { "-print-to-default", "-silent", "-print-settings", "fit", path }) process.StartInfo.ArgumentList.Add(arg);
        if (!process.Start()) throw new InvalidOperationException("Could not start PDF printing.");
        if (!process.WaitForExit(60000)) { try { process.Kill(true); } catch { } throw new TimeoutException("PDF print timed out."); }
        if (process.ExitCode != 0) throw new InvalidOperationException($"PDF print component returned error code {process.ExitCode}.");
    }

    private static void PrintOfficeOrText(string path)
    {
        string? office = FindLibreOffice();
        if (office is null) throw new FileNotFoundException("Install LibreOffice once to print Office, OpenDocument, HTML, XML and text files.");
        string output = Path.Combine(Path.GetTempPath(), "BTPrinter", "Converted");
        Directory.CreateDirectory(output);
        using var process = new Process { StartInfo = new ProcessStartInfo { FileName = office, UseShellExecute = false, CreateNoWindow = true } };
        foreach (string arg in new[] { "--headless", "--convert-to", "pdf", "--outdir", output, path }) process.StartInfo.ArgumentList.Add(arg);
        if (!process.Start()) throw new InvalidOperationException("Could not start LibreOffice.");
        if (!process.WaitForExit(90000)) { try { process.Kill(true); } catch { } throw new TimeoutException("Document conversion timed out."); }
        if (process.ExitCode != 0) throw new InvalidOperationException("LibreOffice could not convert this file.");
        string pdf = Path.Combine(output, Path.GetFileNameWithoutExtension(path) + ".pdf");
        if (!File.Exists(pdf)) throw new FileNotFoundException("Converted PDF was not created.");
        PrintPdf(pdf);
    }

    private static void PrintImage(string path)
    {
        using Image image = Image.FromFile(path);
        using var document = new PrintDocument();
        if (!document.PrinterSettings.IsValid) throw new InvalidOperationException("No valid Windows default printer. Set Brother HL-B2100DB as default.");
        document.DocumentName = Path.GetFileName(path);
        document.PrintPage += (_, e) =>
        {
            if (e.Graphics is null) throw new InvalidOperationException("Printer graphics are unavailable.");
            Rectangle b = e.MarginBounds;
            float scale = Math.Min((float)b.Width / image.Width, (float)b.Height / image.Height);
            int w = (int)(image.Width * scale), h = (int)(image.Height * scale);
            e.Graphics.DrawImage(image, new Rectangle(b.Left + (b.Width - w) / 2, b.Top + (b.Height - h) / 2, w, h));
            e.HasMorePages = false;
        };
        document.Print();
    }

    private static string? FindLibreOffice() => new[]
    {
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "LibreOffice", "program", "soffice.exe"),
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "LibreOffice", "program", "soffice.exe")
    }.FirstOrDefault(File.Exists);

    private static string? FindSumatraPdf() => new[]
    {
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "SumatraPDF", "SumatraPDF.exe"),
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "SumatraPDF", "SumatraPDF.exe"),
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "SumatraPDF", "SumatraPDF.exe")
    }.FirstOrDefault(File.Exists);

    private static void ReadExactly(Stream stream, Span<byte> buffer)
    {
        int offset = 0;
        while (offset < buffer.Length)
        {
            int read = stream.Read(buffer[offset..]);
            if (read == 0) throw new EndOfStreamException("Bluetooth connection ended before file completed.");
            offset += read;
        }
    }

    private static void CopyExactly(Stream input, Stream output, int remaining)
    {
        byte[] buffer = new byte[81920];
        while (remaining > 0)
        {
            int read = input.Read(buffer, 0, Math.Min(buffer.Length, remaining));
            if (read == 0) throw new EndOfStreamException("Bluetooth connection ended before file completed.");
            output.Write(buffer, 0, read);
            remaining -= read;
        }
    }
}
