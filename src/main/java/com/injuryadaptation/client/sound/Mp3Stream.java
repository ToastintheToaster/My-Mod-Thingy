package com.injuryadaptation.client.sound;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.sampled.AudioFormat;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

/** Decodes an MP3 file a little at a time while it plays. */
final class Mp3Stream implements AudioStream {
    private final Path file;
    private final boolean loop;
    private InputStream input;
    private Bitstream bitstream;
    private Decoder decoder;
    private AudioFormat format;
    /** Decoded samples not handed out yet. */
    private short[] pending = new short[0];
    private int pendingFrom;
    private int pendingTo;
    private boolean ended;

    Mp3Stream(Path file, boolean loop) throws IOException {
        this.file = file;
        this.loop = loop;
        open();
        if (!decodeFrame()) {
            close();
            throw new IOException("No MP3 audio found in " + file.getFileName());
        }
    }

    private void open() throws IOException {
        input = new BufferedInputStream(Files.newInputStream(file));
        bitstream = new Bitstream(input);
        decoder = new Decoder();
    }

    private boolean decodeFrame() throws IOException {
        // A few damaged frames are common in MP3s and can be skipped.
        for (int attempts = 0; attempts < 50; attempts++) {
            Header header;
            try {
                header = bitstream.readFrame();
            } catch (JavaLayerException e) {
                continue;
            }
            if (header == null) return false;
            try {
                SampleBuffer samples = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                if (format == null) format = new AudioFormat(samples.getSampleFrequency(), 16, samples.getChannelCount(), true, false);
                pending = samples.getBuffer();
                pendingFrom = 0;
                pendingTo = samples.getBufferLength();
                return true;
            } catch (JavaLayerException | RuntimeException e) {
                // Try the next frame.
            } finally {
                bitstream.closeFrame();
            }
        }
        return false;
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        ByteBuffer out = BufferUtils.createByteBuffer(size & ~3).order(ByteOrder.nativeOrder());
        while (out.remaining() >= 2 && !ended) {
            if (pendingFrom >= pendingTo && !decodeFrame()) {
                closeFile();
                if (loop) open();
                if (!loop || !decodeFrame()) ended = true;
                continue;
            }
            while (pendingFrom < pendingTo && out.remaining() >= 2) out.putShort(pending[pendingFrom++]);
        }
        out.flip();
        return out;
    }

    private void closeFile() throws IOException {
        try {
            bitstream.close();
        } catch (JavaLayerException e) {
            // The file itself is closed below.
        }
        input.close();
    }

    @Override
    public void close() throws IOException {
        ended = true;
        closeFile();
    }
}
