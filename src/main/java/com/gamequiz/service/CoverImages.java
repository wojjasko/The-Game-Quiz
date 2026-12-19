package com.gamequiz.service;

import com.gamequiz.config.QuizProperties;
import com.gamequiz.domain.GameSession;
import com.gamequiz.domain.common.GamePhase;
import com.gamequiz.domain.stage2.Stage2State;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stage-2 covers. The files live in the non-public {@code data/covers} directory, so a sharp image can never be
 * fetched early: levels 1..3 are blurred here on the server and only level 4 returns the original bytes.
 */
@Service
public class CoverImages {

    /** Blur strength in percent for levels 1..3. */
    private static final int[] BLUR_PERCENT = {85, 65, 50};
    private static final int MAX_SIDE = 1000;
    private static final double MAX_RADIUS_FRACTION = 0.10;

    private final GameRegistry registry;
    private final Path directory;
    private final Map<String, byte[]> cache = new ConcurrentHashMap<>();

    public CoverImages(GameRegistry registry, QuizProperties properties) {
        this.registry = registry;
        this.directory = Path.of(properties.getDataDir()).toAbsolutePath().normalize().resolve("covers");
    }

    private final java.util.concurrent.ExecutorService warmer = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "cover-warmup");
        thread.setDaemon(true);
        return thread;
    });
    private final java.util.Set<String> warming = ConcurrentHashMap.newKeySet();

    /**
     * Renders the blurred levels of these covers in the background (once per file), so that the first request
     * during the game does not have to wait for decoding a large image.
     */
    public void warmUp(java.util.List<com.gamequiz.domain.stage2.Stage2Question> questions) {
        for (var question : questions) {
            String file = question.cover();
            if (!warming.add(file)) {
                continue;
            }
            warmer.execute(() -> {
                try {
                    for (int level = 1; level < Stage2State.REVEAL_LEVEL; level++) {
                        render(file, level);
                    }
                } catch (RuntimeException e) {
                    warming.remove(file); // missing or broken file: the real request reports the error
                }
            });
        }
    }

    /** A cover ready to be sent. */
    public record Cover(byte[] bytes, MediaType type) {
    }

    /** Whether the cover file exists (used to warn about missing files). */
    public boolean exists(String file) {
        return Files.isRegularFile(directory.resolve(file));
    }

    /** The cover of the selected question in its current level, or {@code null} when it must stay hidden. */
    public Cover current(String code) {
        GameSession session = registry.require(code);
        record Pick(String file, int level) {
        }
        Pick pick = session.locked(() -> {
            if (session.phase() != GamePhase.STAGE_2) {
                return null;
            }
            Stage2State state = session.stage2();
            int number = state.selectedQuestion();
            return new Pick(state.question(number).cover(), state.level(number));
        });
        if (pick == null || pick.level() == 0) {
            return null;
        }
        return render(pick.file(), pick.level());
    }

    Cover render(String file, int level) {
        Path path = directory.resolve(file).normalize();
        if (!path.startsWith(directory) || !Files.isRegularFile(path)) {
            throw new java.util.NoSuchElementException("Cover file is missing: " + file);
        }
        try {
            if (level >= Stage2State.REVEAL_LEVEL) {
                return new Cover(Files.readAllBytes(path), typeOf(file));
            }
            byte[] bytes = cache.get(file + "#" + level);
            if (bytes == null) {
                bytes = blurred(path, BLUR_PERCENT[level - 1]);
                cache.put(file + "#" + level, bytes);
            }
            return new Cover(bytes, MediaType.IMAGE_JPEG);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static MediaType typeOf(String file) {
        String name = file.toLowerCase(Locale.ROOT);
        if (name.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".jfif")) {
            return MediaType.IMAGE_JPEG;
        }
        throw new IllegalArgumentException("Unsupported cover format (use JPG, JFIF or PNG): " + file);
    }

    private static byte[] blurred(Path path, int percent) throws IOException {
        typeOf(path.getFileName().toString());
        BufferedImage source = ImageIO.read(path.toFile());
        if (source == null) {
            throw new IllegalArgumentException("Cover is not a readable JPG/PNG: " + path.getFileName());
        }
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int w = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.drawImage(source, 0, 0, w, h, null);
        g.dispose();

        double fraction = percent / 100.0;
        int radius = (int) Math.max(1, Math.round(fraction * fraction * MAX_RADIUS_FRACTION * Math.max(w, h)));
        int[] pixels = image.getRGB(0, 0, w, h, null, 0, w);
        for (int pass = 0; pass < 3; pass++) {
            pixels = boxBlur(pixels, w, h, radius, true);
            pixels = boxBlur(pixels, w, h, radius, false);
        }
        image.setRGB(0, 0, w, h, pixels, 0, w);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    /** One separable box-blur pass (edge pixels are clamped). */
    private static int[] boxBlur(int[] in, int w, int h, int r, boolean horizontal) {
        int[] out = new int[in.length];
        int lines = horizontal ? h : w;
        int length = horizontal ? w : h;
        int window = 2 * r + 1;
        for (int line = 0; line < lines; line++) {
            int sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[index(line, clamp(i, length), w, horizontal)];
                sr += c >> 16 & 0xFF;
                sg += c >> 8 & 0xFF;
                sb += c & 0xFF;
            }
            for (int i = 0; i < length; i++) {
                out[index(line, i, w, horizontal)] = (sr / window) << 16 | (sg / window) << 8 | (sb / window);
                int add = in[index(line, clamp(i + r + 1, length), w, horizontal)];
                int sub = in[index(line, clamp(i - r, length), w, horizontal)];
                sr += (add >> 16 & 0xFF) - (sub >> 16 & 0xFF);
                sg += (add >> 8 & 0xFF) - (sub >> 8 & 0xFF);
                sb += (add & 0xFF) - (sub & 0xFF);
            }
        }
        return out;
    }

    private static int index(int line, int pos, int w, boolean horizontal) {
        return horizontal ? line * w + pos : pos * w + line;
    }

    private static int clamp(int i, int length) {
        return Math.max(0, Math.min(length - 1, i));
    }
}
