// Dream Visual Replay: the sound of the computer (WASAPI loopback of the default output) and, if asked, the default
// microphone, mixed and written to stdout as raw 48 kHz 16-bit stereo, in real time. When nothing plays, silence is
// written, so the sound keeps pace with the picture. Built with the C# compiler of .NET Framework 4.x, which every
// Windows 10 and 11 has:  csc /nologo /optimize /out:dvaudio.exe dvaudio.cs
//
// Usage: dvaudio.exe [--game] [--mic] [--mic-volume 1.0] [--game-volume 1.0]
// Ends when stdout is closed or stdin reaches its end (the game is gone).

using System;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading;

static class DvAudio {
    const int RATE = 48000;

    [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")]
    class MMDeviceEnumerator {}

    [ComImport, Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDeviceEnumerator {
        int EnumAudioEndpoints(int dataFlow, int stateMask, out IntPtr devices);
        [PreserveSig] int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice device);
    }

    [ComImport, Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDevice {
        [PreserveSig] int Activate(ref Guid iid, int clsCtx, IntPtr activationParams, [MarshalAs(UnmanagedType.IUnknown)] out object iface);
    }

    [ComImport, Guid("1CB9AD4C-DBFA-4c32-B178-C2F568A703B2"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioClient {
        [PreserveSig] int Initialize(int shareMode, int streamFlags, long bufferDuration, long periodicity, IntPtr format, IntPtr sessionGuid);
        [PreserveSig] int GetBufferSize(out uint frames);
        [PreserveSig] int GetStreamLatency(out long latency);
        [PreserveSig] int GetCurrentPadding(out uint padding);
        [PreserveSig] int IsFormatSupported(int shareMode, IntPtr format, out IntPtr closest);
        [PreserveSig] int GetMixFormat(out IntPtr format);
        [PreserveSig] int GetDevicePeriod(out long defaultPeriod, out long minimumPeriod);
        [PreserveSig] int Start();
        [PreserveSig] int Stop();
        [PreserveSig] int Reset();
        [PreserveSig] int SetEventHandle(IntPtr handle);
        [PreserveSig] int GetService(ref Guid iid, [MarshalAs(UnmanagedType.IUnknown)] out object service);
    }

    [ComImport, Guid("C8ADBD64-E71E-48a0-A4DE-185C395CD317"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioCaptureClient {
        [PreserveSig] int GetBuffer(out IntPtr data, out uint frames, out uint flags, out ulong devicePosition, out ulong qpcPosition);
        [PreserveSig] int ReleaseBuffer(uint frames);
        [PreserveSig] int GetNextPacketSize(out uint frames);
    }

    /** One capture: the loopback of an output, or a microphone; read into a queue of 48 kHz stereo floats. */
    sealed class Source {
        IAudioClient client;
        IAudioCaptureClient capture;
        int channels, rate, bits;
        bool isFloat;
        public float Volume = 1.0f;
        // what has come in and not been mixed yet, at 48 kHz stereo
        float[] queue = new float[RATE * 2 * 4];
        int queued;
        double step, pos; // resampling: source frames per output frame
        float lastL, lastR;

        public static Source Open(bool loopback) {
            try {
                var e = (IMMDeviceEnumerator) new MMDeviceEnumerator();
                IMMDevice dev;
                if (e.GetDefaultAudioEndpoint(loopback ? 0 : 1, 0, out dev) != 0 || dev == null) return null;
                Guid iid = typeof(IAudioClient).GUID;
                object o;
                if (dev.Activate(ref iid, 23, IntPtr.Zero, out o) != 0) return null;
                var s = new Source();
                s.client = (IAudioClient) o;
                IntPtr fmt;
                if (s.client.GetMixFormat(out fmt) != 0) return null;
                short tag = Marshal.ReadInt16(fmt, 0);
                s.channels = Marshal.ReadInt16(fmt, 2);
                s.rate = Marshal.ReadInt32(fmt, 4);
                s.bits = Marshal.ReadInt16(fmt, 14);
                s.isFloat = tag == 3 || (tag == unchecked((short) 0xFFFE) && Marshal.ReadInt32(fmt, 24) == 3);
                int flags = loopback ? 0x00020000 : 0; // AUDCLNT_STREAMFLAGS_LOOPBACK
                if (s.client.Initialize(0, flags, 2000000, 0, fmt, IntPtr.Zero) != 0) return null;
                Guid cid = typeof(IAudioCaptureClient).GUID;
                object c;
                if (s.client.GetService(ref cid, out c) != 0) return null;
                s.capture = (IAudioCaptureClient) c;
                s.step = (double) s.rate / RATE;
                s.client.Start();
                return s;
            } catch (Exception) {
                return null;
            }
        }

        /** Takes what the device has captured since the last call. */
        public void Pull() {
            uint packet;
            while (this.capture.GetNextPacketSize(out packet) == 0 && packet > 0) {
                IntPtr data; uint frames, flags; ulong dp, qp;
                if (this.capture.GetBuffer(out data, out frames, out flags, out dp, out qp) != 0) return;
                bool silent = (flags & 2) != 0;
                int stride = this.channels * this.bits / 8;
                for (int f = 0; f < frames; f++) {
                    float l = 0, r = 0;
                    if (!silent) {
                        l = Sample(data, f * stride);
                        r = this.channels > 1 ? Sample(data, f * stride + this.bits / 8) : l;
                    }
                    Feed(l, r);
                }
                this.capture.ReleaseBuffer(frames);
            }
        }

        float Sample(IntPtr data, int offset) {
            if (this.isFloat && this.bits == 32) return BitConverter.ToSingle(BitConverter.GetBytes(Marshal.ReadInt32(data, offset)), 0);
            if (this.bits == 16) return Marshal.ReadInt16(data, offset) / 32768f;
            if (this.bits == 32) return Marshal.ReadInt32(data, offset) / 2147483648f;
            if (this.bits == 24) {
                int v = Marshal.ReadByte(data, offset) | (Marshal.ReadByte(data, offset + 1) << 8) | ((sbyte) Marshal.ReadByte(data, offset + 2) << 16);
                return v / 8388608f;
            }
            return 0;
        }

        /** One source frame in; out at 48 kHz by linear steps between frames. */
        void Feed(float l, float r) {
            while (this.pos <= 1.0) {
                float t = (float) this.pos;
                Push(this.lastL + (l - this.lastL) * t, this.lastR + (r - this.lastR) * t);
                this.pos += this.step;
            }
            this.pos -= 1.0;
            this.lastL = l;
            this.lastR = r;
        }

        void Push(float l, float r) {
            if (this.queued + 2 > this.queue.Length) {
                // more than four seconds behind: drop the oldest second
                Array.Copy(this.queue, RATE * 2, this.queue, 0, this.queued - RATE * 2);
                this.queued -= RATE * 2;
            }
            this.queue[this.queued++] = l;
            this.queue[this.queued++] = r;
        }

        /** Adds up to {@code frames} frames into {@code mix}; missing ones are silence. */
        public void MixInto(float[] mix, int frames) {
            int have = Math.Min(frames * 2, this.queued);
            for (int i = 0; i < have; i++) mix[i] += this.queue[i] * this.Volume;
            Array.Copy(this.queue, have, this.queue, 0, this.queued - have);
            this.queued -= have;
        }
    }

    static int Main(string[] args) {
        bool game = false, mic = false;
        float gameVol = 1, micVol = 1;
        for (int i = 0; i < args.Length; i++) {
            if (args[i] == "--game") game = true;
            else if (args[i] == "--mic") mic = true;
            else if (args[i] == "--game-volume" && i + 1 < args.Length) gameVol = float.Parse(args[++i], System.Globalization.CultureInfo.InvariantCulture);
            else if (args[i] == "--mic-volume" && i + 1 < args.Length) micVol = float.Parse(args[++i], System.Globalization.CultureInfo.InvariantCulture);
        }
        Source g = game ? Source.Open(true) : null;
        Source m = mic ? Source.Open(false) : null;
        if (g != null) g.Volume = gameVol;
        if (m != null) m.Volume = micVol;
        Console.Error.WriteLine("dvaudio: game=" + (g != null) + " mic=" + (m != null));

        // the game closing our stdin means it is gone
        new Thread(() => {
            try { Console.OpenStandardInput().CopyTo(Stream.Null); } catch (Exception) {}
            Environment.Exit(0);
        }) { IsBackground = true }.Start();

        Stream output = Console.OpenStandardOutput();
        var clock = System.Diagnostics.Stopwatch.StartNew();
        long written = 0; // frames
        float[] mix = new float[RATE * 2];
        byte[] bytes = new byte[RATE * 4];
        try {
            while (true) {
                Thread.Sleep(10);
                if (g != null) g.Pull();
                if (m != null) m.Pull();
                // as many frames as real time asks for: silence where a source has nothing
                long due = (long) (clock.Elapsed.TotalSeconds * RATE) - written;
                if (due <= 0) continue;
                int frames = (int) Math.Min(due, RATE);
                Array.Clear(mix, 0, frames * 2);
                if (g != null) g.MixInto(mix, frames);
                if (m != null) m.MixInto(mix, frames);
                for (int i = 0; i < frames * 2; i++) {
                    float v = Math.Max(-1f, Math.Min(1f, mix[i]));
                    short s = (short) (v * 32767f);
                    bytes[i * 2] = (byte) s;
                    bytes[i * 2 + 1] = (byte) (s >> 8);
                }
                output.Write(bytes, 0, frames * 4);
                output.Flush();
                written += frames;
            }
        } catch (IOException) {
            return 0; // the reader is gone
        }
    }
}
