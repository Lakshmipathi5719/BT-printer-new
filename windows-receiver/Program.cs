using System.Buffers.Binary;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Printing;
using InTheHand.Net.Sockets;

namespace BTPrinter.WindowsReceiver;

internal static class Program
{
    private static readonly Guid SppUuid =
        Guid.Parse("00001101-0000-1000-8000-00805F9B34FB");
    private const int MaxFileBytes = 25 * 1024 * 1024;

    private static int Main()
    {
        Console.Title = "BT Printer - Windows Receiver";
        Console.WriteLine("======================================");
        Console.WriteLine("       BT PRINTER - PC RECEIVER");
        Console.WriteLine("======================================");
        Console.WriteLine("Bluetooth Classic (SPP) + print receiver");
        Console.WriteLine("Received files are saved in Documents\\BTPrinter\\Received.");
        Console.WriteLine("Press Ctrl+C to stop.\n");

        using var listener = new BluetoothListener(SppUuid);
        listener.ServiceName = "BT Printer";
        try
        {
            listener.Start();
            Console.WriteLine("Receiver started. Waiting for your paired phone...\n");

            while (true)
            {
                using var client = listener.AcceptBluetoothClient();
                Console.WriteLine("Phone connected. Receiving...");
                try
                {
                    var savedPath = ReceiveOneFile(client);
                    Console.WriteLine($"\nFILE RECEIVED: {savedPath}");
                    AskAndPrint(savedPath);
                }
                catch (Exception ex)
                {
                    Console.WriteLine($"\nReceive/print error: {ex.Message}\n");
                }
            }
        }
        catch (PlatformNotSupportedException)
        {
            Console.WriteLine("This Windows Bluetooth stack does not support an RFCOMM server.");
            Console.WriteLine("Check the Bluetooth adapter and its Windows driver.");
            return 2;
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Receiver stopped: {ex.Message}");
            return 1;
        }
    }

    private static string ReceiveOneFile(BluetoothClient client)
    {
        using var stream = client.GetStream();
        Span<byte> header = stackalloc byte[4];
        ReadExactly(stream, header);

        int length = BinaryPrimitives.ReadInt32BigEndian(header);
        if (length <= 0 || length > MaxFileBytes)
            throw new InvalidDataException("Invalid file size. Maximum supported size is 25 MB.");

        string extension = ReadAndIdentifyFile(stream, length, out byte[] firstBytes);
        string folder = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments),
            "BTPrinter", "Received");
        Directory.CreateDirectory(folder);

        string fileName = $"Received_{DateTime.Now:yyyyMMdd_HHmmss}_{Guid.NewGuid():N}{extension}";
        string destination = Path.Combine(folder, fileName);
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

    private static string ReadAndIdentifyFile(Stream stream, int length, out byte[] firstBytes)
    {
        int prefixLength = Math.Min(length, 8);
        firstBytes = new byte[prefixLength];
        ReadExactly(stream, firstBytes);

        if (firstBytes.Length >= 5 &&
            firstBytes[0] == (byte)'%' && firstBytes[1] == (byte)'P' &&
            firstBytes[2] == (byte)'D' && firstBytes[3] == (byte)'F' &&
            firstBytes[4] == (byte)'-')
            return ".pdf";

        if (firstBytes.Length >= 3 &&
            firstBytes[0] == 0xFF && firstBytes[1] == 0xD8 && firstBytes[2] == 0xFF)
            return ".jpg";

        byte[] png = { 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };
        if (firstBytes.Length == 8 && firstBytes.SequenceEqual(png))
            return ".png";

        throw new InvalidDataException("Unsupported file. Send a PDF, JPG, or PNG file.");
    }

    private static void AskAndPrint(string path)
    {
        Console.Write("Print this file on the Windows default printer now? (Y/N): ");
        string? answer = Console.ReadLine();
        if (!string.Equals(answer?.Trim(), "Y", StringComparison.OrdinalIgnoreCase))
        {
            Console.WriteLine("Saved only. You can print it later from the Received folder.\n");
            return;
        }

        try
        {
            if (Path.GetExtension(path).Equals(".pdf", StringComparison.OrdinalIgnoreCase))
                PrintPdf(path);
            else
                PrintImage(path);

            Console.WriteLine("Print command submitted to Windows. Check the printer queue and device for the final result.\n");
        }
        catch (Exception ex)
        {
            Console.WriteLine($"Printing failed: {ex.Message}");
            Console.WriteLine("The received file is still saved and can be printed manually.\n");
        }
    }

    private static void PrintPdf(string path)
    {
        string? sumatra = FindSumatraPdf();
        if (sumatra is null)
            throw new FileNotFoundException(
                "SumatraPDF was not found. Install SumatraPDF once, then restart this receiver.");

        using var process = new Process
        {
            StartInfo = new ProcessStartInfo
            {
                FileName = sumatra,
                UseShellExecute = false,
                CreateNoWindow = true
            }
        };
        process.StartInfo.ArgumentList.Add("-print-to-default");
        process.StartInfo.ArgumentList.Add("-silent");
        process.StartInfo.ArgumentList.Add("-print-settings");
        process.StartInfo.ArgumentList.Add("fit");
        process.StartInfo.ArgumentList.Add(path);

        if (!process.Start())
            throw new InvalidOperationException("Could not start the PDF print component.");

        if (!process.WaitForExit(60000))
        {
            try { process.Kill(true); } catch { }
            throw new TimeoutException("PDF print command timed out after 60 seconds.");
        }

        if (process.ExitCode != 0)
            throw new InvalidOperationException($"PDF print component returned error code {process.ExitCode}.");
    }

    private static string? FindSumatraPdf()
    {
        var candidates = new[]
        {
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "SumatraPDF", "SumatraPDF.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "SumatraPDF", "SumatraPDF.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "SumatraPDF", "SumatraPDF.exe")
        };
        return candidates.FirstOrDefault(File.Exists);
    }

    private static void PrintImage(string path)
    {
        using Image image = Image.FromFile(path);
        using var document = new PrintDocument();
        if (!document.PrinterSettings.IsValid)
            throw new InvalidOperationException("Windows has no valid default printer. Set Brother HL-B2100DB as the default printer.");

        document.DocumentName = Path.GetFileName(path);
        document.PrintPage += (_, e) =>
        {
            if (e.Graphics is null) throw new InvalidOperationException("Printer graphics are unavailable.");

            Rectangle bounds = e.MarginBounds;
            float scale = Math.Min((float)bounds.Width / image.Width, (float)bounds.Height / image.Height);
            int width = (int)(image.Width * scale);
            int height = (int)(image.Height * scale);
            int x = bounds.Left + (bounds.Width - width) / 2;
            int y = bounds.Top + (bounds.Height - height) / 2;
            e.Graphics.DrawImage(image, new Rectangle(x, y, width, height));
            e.HasMorePages = false;
        };
        document.Print();
    }

    private static void ReadExactly(Stream stream, Span<byte> buffer)
    {
        int offset = 0;
        while (offset < buffer.Length)
        {
            int read = stream.Read(buffer[offset..]);
            if (read == 0) throw new EndOfStreamException("Bluetooth connection ended before the file was complete.");
            offset += read;
        }
    }

    private static void CopyExactly(Stream input, Stream output, int remaining)
    {
        byte[] buffer = new byte[81920];
        while (remaining > 0)
        {
            int read = input.Read(buffer, 0, Math.Min(buffer.Length, remaining));
            if (read == 0) throw new EndOfStreamException("Bluetooth connection ended before the file was complete.");
            output.Write(buffer, 0, read);
            remaining -= read;
        }
    }
}
