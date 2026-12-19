import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;

public class BackgroundMusic {
    static final AudioFormat FORMAT = new AudioFormat(22050, 16, 2, true, false);
    private static final int BUFFER_BYTES = 4096;
    private static final double VOLUME = 0.22;
    private static final double FADE_SECONDS = 0.35;

    /*
     * Music sources displayed in the in-game CreditsPanel:
     * Carefree / Kevin MacLeod: https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1400037
     * Dream Culture / Kevin MacLeod: https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1300046
     * Both track pages specify Creative Commons Attribution 4.0 (CC BY 4.0).
     */
    private static final String DAY_FILE = "carefree.wav";
    private static final String NIGHT_FILE = "dream-culture.wav";

    @FunctionalInterface
    interface TrackLoader {
        AudioInputStream open(boolean night) throws Exception;
    }

    @FunctionalInterface
    interface OutputFactory {
        SourceDataLine create() throws Exception;
    }

    private final TrackLoader tracks;
    private final OutputFactory outputs;
    private volatile boolean night;
    private volatile boolean muted;
    private volatile String failure;
    private volatile PlaybackSession session;

    public BackgroundMusic() {
        this(BackgroundMusic::openTrack, () -> AudioSystem.getSourceDataLine(FORMAT));
    }

    BackgroundMusic(TrackLoader tracks, OutputFactory outputs) {
        this.tracks = tracks;
        this.outputs = outputs;
    }

    public void setNight(boolean night) {
        this.night = night;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public boolean isMuted() {
        return muted;
    }

    public String failureMessage() {
        return failure;
    }

    public synchronized void start() {
        if (session != null && !session.cancelled && session.worker.isAlive() && failure == null) {
            return;
        }
        failure = null;
        session = new PlaybackSession();
        session.worker.start();
    }

    public synchronized void stop() {
        PlaybackSession previous = session;
        session = null;
        if (previous != null) {
            previous.cancel();
        }
    }

    private final class PlaybackSession implements Runnable {
        final Thread worker = new Thread(this, "campus-background-music");
        volatile boolean cancelled;
        volatile SourceDataLine line;
        double gain;

        PlaybackSession() {
            worker.setDaemon(true);
        }

        void cancel() {
            cancelled = true;
            worker.interrupt();
            // Closing the output releases a pending audio write without waiting on the Swing thread.
            SourceDataLine output = line;
            if (output != null) {
                Thread closer = new Thread(output::close, "campus-music-close");
                closer.setDaemon(true);
                closer.start();
            }
        }

        @Override
        public void run() {
            AudioInputStream stream = null;
            try {
                boolean currentNight = night;
                stream = tracks.open(currentNight);
                line = outputs.create();
                if (cancelled) {
                    return;
                }
                line.open(FORMAT, BUFFER_BYTES * 2);
                line.start();
                byte[] buffer = new byte[BUFFER_BYTES];
                boolean restartedEmptyTrack = false;

                while (!cancelled) {
                    boolean switching = currentNight != night;
                    if (switching && gain <= 0) {
                        stream.close();
                        currentNight = night;
                        stream = tracks.open(currentNight);
                        restartedEmptyTrack = false;
                        switching = false;
                    }

                    int length = stream.read(buffer);
                    if (length < 0) {
                        if (restartedEmptyTrack) {
                            throw new IOException("Music track contains no audio frames");
                        }
                        stream.close();
                        stream = tracks.open(currentNight);
                        restartedEmptyTrack = true;
                        continue;
                    }
                    if (length == 0) {
                        continue;
                    }
                    restartedEmptyTrack = false;
                    scaleSamples(buffer, length, switching || muted ? 0 : VOLUME);
                    int offset = 0;
                    while (offset < length && !cancelled) {
                        int written = line.write(buffer, offset, length - offset);
                        if (written <= 0 && !cancelled) {
                            throw new IOException("Music output stopped accepting audio frames");
                        }
                        offset += written;
                    }
                }
            } catch (Exception exception) {
                if (!cancelled && session == this) {
                    failure = "Background music is unavailable. You can retry with the Music button.";
                    System.err.println("Unable to play background music: " + exception.getMessage());
                }
            } finally {
                if (stream != null) {
                    try {
                        stream.close();
                    } catch (IOException ignored) {
                    }
                }
                if (line != null) {
                    line.close();
                }
            }
        }

        private void scaleSamples(byte[] buffer, int length, double target) {
            double step = VOLUME / (FORMAT.getSampleRate() * FADE_SECONDS);
            for (int frame = 0; frame < length; frame += FORMAT.getFrameSize()) {
                gain += Math.max(-step, Math.min(step, target - gain));
                for (int channel = 0; channel < FORMAT.getChannels(); channel++) {
                    int offset = frame + channel * 2;
                    short sample = (short) ((buffer[offset] & 255) | ((buffer[offset + 1] & 255) << 8));
                    short scaled = (short) Math.round(sample * gain);
                    buffer[offset] = (byte) scaled;
                    buffer[offset + 1] = (byte) (scaled >> 8);
                }
            }
        }
    }

    private static AudioInputStream openTrack(boolean night) throws Exception {
        String filename = night ? NIGHT_FILE : DAY_FILE;
        InputStream resource = new BufferedInputStream(GameAssets.open("music/" + filename));
        AudioInputStream original;
        try {
            original = AudioSystem.getAudioInputStream(resource);
        } catch (Exception exception) {
            resource.close();
            throw exception;
        }
        if (original.getFormat().matches(FORMAT)) {
            return original;
        }
        try {
            return AudioSystem.getAudioInputStream(FORMAT, original);
        } catch (Exception exception) {
            original.close();
            throw exception;
        }
    }
}

