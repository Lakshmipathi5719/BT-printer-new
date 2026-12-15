using System.Buffers.Binary;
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
        Console.WriteLine("Bluetooth Classic (SPP) receiver");
        Console.WriteLine("Waiting for a file from your paired phone...");
        Console.WriteLine("Keep this window open while sending.");
        Console.WriteLine("Press Ctrl+C to stop.\n");

        using var listener = new BluetoothListener(SppUuid);
        listener.ServiceName = "BT Printer";
        try
        {
            listener.Start();
            Console.WriteLine("Receiver started. Send a PDF or image from the Android app.\n");

            while (true)
            {
                using var client = listener.AcceptBluetoothClient();
                Console.WriteLine("Phone connected. Receiving...");
                try
                {
                    var savedPath = ReceiveOneFile(client);
                    Console.WriteLine($"\nSUCCESS: File received.");
                    Console.WriteLine($"Saved to: {savedPath}");
                    Console.WriteLine("Open the file and choose Print from its application.");
                    Console.WriteLine("The receiver does not claim that paper has printed.\n");
                }
                catch (Exception ex)
                {
                    Console.WriteLine($"\nReceive failed: {ex.Message}\n");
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
