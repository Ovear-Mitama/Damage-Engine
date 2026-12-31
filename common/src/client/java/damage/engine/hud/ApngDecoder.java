package damage.engine.hud;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * 纯 Java 的 APNG 解码器（不依赖 ImageIO）。
 * 支持 PNG 的常见颜色类型（灰度 / RGB / 索引 / 灰度+alpha / RGBA，1/2/4/8/16 位），
 * 以及 APNG 的帧控制块（fcTL）、帧数据块（fdAT）、dispose_op 与 blend_op 合成。
 * 不支持隔行扫描（interlace != 0）的图片（此时返回 null，由调用方回退到单帧读取）。
 */
public final class ApngDecoder {

    private static final byte[] SIG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private ApngDecoder() {
    }

    public static final class Frame {
        /** 合成后的整幅画布像素（ARGB）。 */
        public final int[] argb;
        public final int delayMs;

        Frame(int[] argb, int delayMs) {
            this.argb = argb;
            this.delayMs = delayMs;
        }
    }

    public static final class Animation {
        public final int width;
        public final int height;
        public final List<Frame> frames;

        Animation(int width, int height, List<Frame> frames) {
            this.width = width;
            this.height = height;
            this.frames = frames;
        }
    }

    private static final class Fctl {
        int width;
        int height;
        int x;
        int y;
        int delayNum;
        int delayDen;
        int disposeOp;
        int blendOp;
        final ByteArrayOutputStream data = new ByteArrayOutputStream();
    }

    /** 是否带 APNG 的 acTL 块（只看块结构，不做完整校验）。 */
    public static boolean isApng(byte[] data) {
        if (data == null || data.length < 8) return false;
        for (int i = 0; i < 8; i++) {
            if (data[i] != SIG[i]) return false;
        }
        int pos = 8;
        while (pos + 12 <= data.length) {
            int len = readInt(data, pos);
            if (len < 0 || pos + 12 + (long) len > data.length) return false;
            String type = new String(data, pos + 4, 4, StandardCharsets.ISO_8859_1);
            if ("acTL".equals(type)) return true;
            if ("IDAT".equals(type)) return false; // acTL 必须在 IDAT 之前
            pos += 12 + len;
        }
        return false;
    }

    public static Animation decode(byte[] data) throws IOException {
        if (data == null || data.length < 8) return null;
        for (int i = 0; i < 8; i++) {
            if (data[i] != SIG[i]) return null;
        }
        int width = 0;
        int height = 0;
        int bitDepth = 8;
        int colorType = 6;
        int interlace = 0;
        int numFrames = 0;
        int[] palette = null;
        int[] paletteAlpha = null;

        List<Fctl> frames = new ArrayList<>();

        int pos = 8;
        while (pos + 12 <= data.length) {
            int len = readInt(data, pos);
            if (len < 0 || pos + 12 + (long) len > data.length) break;
            String type = new String(data, pos + 4, 4, StandardCharsets.ISO_8859_1);
            int dataStart = pos + 8;
            switch (type) {
                case "IHDR" -> {
                    width = readInt(data, dataStart);
                    height = readInt(data, dataStart + 4);
                    bitDepth = data[dataStart + 8] & 0xFF;
                    colorType = data[dataStart + 9] & 0xFF;
                    interlace = data[dataStart + 12] & 0xFF;
                }
                case "PLTE" -> {
                    int n = len / 3;
                    palette = new int[n];
                    for (int i = 0; i < n; i++) {
                        int r = data[dataStart + i * 3] & 0xFF;
                        int g = data[dataStart + i * 3 + 1] & 0xFF;
                        int b = data[dataStart + i * 3 + 2] & 0xFF;
                        palette[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
                    }
                }
                case "tRNS" -> {
                    if (colorType == 3) {
                        paletteAlpha = new int[len];
                        for (int i = 0; i < len; i++) paletteAlpha[i] = data[dataStart + i] & 0xFF;
                    }
                }
                case "acTL" -> numFrames = readInt(data, dataStart);
                case "fcTL" -> {
                    Fctl f = new Fctl();
                    f.width = readInt(data, dataStart + 4);
                    f.height = readInt(data, dataStart + 8);
                    f.x = readInt(data, dataStart + 12);
                    f.y = readInt(data, dataStart + 16);
                    f.delayNum = readShort(data, dataStart + 20);
                    f.delayDen = readShort(data, dataStart + 22);
                    f.disposeOp = data[dataStart + 24] & 0xFF;
                    f.blendOp = data[dataStart + 25] & 0xFF;
                    frames.add(f);
                }
                case "fdAT" -> {
                    if (!frames.isEmpty() && len > 4) {
                        frames.get(frames.size() - 1).data.write(data, dataStart + 4, len - 4);
                    }
                }
                case "IDAT" -> {
                    // 只有在 fcTL 之后出现的 IDAT 才是动画的第一帧（否则是默认图，忽略）
                    if (!frames.isEmpty()) {
                        frames.get(frames.size() - 1).data.write(data, dataStart, len);
                    }
                }
                default -> {
                }
            }
            pos += 12 + len;
        }

        if (width <= 0 || height <= 0 || frames.isEmpty()) return null;
        if (interlace != 0) return null;
        if (colorType == 3 && palette == null) return null;

        int[] pal = palette;
        if (pal != null && paletteAlpha != null) {
            pal = palette.clone();
            for (int i = 0; i < pal.length && i < paletteAlpha.length; i++) {
                pal[i] = (paletteAlpha[i] << 24) | (pal[i] & 0x00FFFFFF);
            }
        }

        int canvasW = width;
        int canvasH = height;
        int[] canvas = new int[canvasW * canvasH];
        List<Frame> outFrames = new ArrayList<>();

        int count = (numFrames > 0) ? Math.min(numFrames, frames.size()) : frames.size();
        for (int fi = 0; fi < count; fi++) {
            Fctl f = frames.get(fi);
            if (f.width <= 0 || f.height <= 0) continue;
            int[] saved = null;
            if (f.disposeOp == 2) {
                saved = canvas.clone();
            }
            byte[] inflated;
            int[] pixels = decodeFrame(f.data.toByteArray(), f.width, f.height, bitDepth, colorType, pal);
            for (int y = 0; y < f.height; y++) {
                int cy = f.y + y;
                if (cy < 0 || cy >= canvasH) continue;
                for (int x = 0; x < f.width; x++) {
                    int cx = f.x + x;
                    if (cx < 0 || cx >= canvasW) continue;
                    int src = pixels[y * f.width + x];
                    int dst = canvas[cy * canvasW + cx];
                    canvas[cy * canvasW + cx] = f.blendOp == 0 ? src : blendOver(dst, src);
                }
            }
            int delayMs = delayMillis(f.delayNum, f.delayDen);
            outFrames.add(new Frame(canvas.clone(), delayMs));

            if (f.disposeOp == 1) {
                for (int y = 0; y < f.height; y++) {
                    int cy = f.y + y;
                    if (cy < 0 || cy >= canvasH) continue;
                    for (int x = 0; x < f.width; x++) {
                        int cx = f.x + x;
                        if (cx < 0 || cx >= canvasW) continue;
                        canvas[cy * canvasW + cx] = 0;
                    }
                }
            } else if (f.disposeOp == 2) {
                canvas = saved;
            }
        }
        if (outFrames.isEmpty()) return null;
        return new Animation(width, height, outFrames);
    }

    private static int delayMillis(int num, int den) {
        if (den == 0) den = 100;
        if (num == 0) return 100;
        long ms = Math.round(num * 1000.0 / den);
        return (int) Math.max(20, ms);
    }

    /** source-over 合成 (src 盖在 dst 上)，均为未预乘 ARGB。 */
    private static int blendOver(int dst, int src) {
        int sa = (src >>> 24) & 0xFF;
        if (sa == 0) return dst;
        if (sa == 255) return src;
        int da = (dst >>> 24) & 0xFF;
        if (da == 0) return src;
        float s = sa / 255f;
        float d = da / 255f;
        float oa = s + d * (1f - s);
        int outA = Math.round(oa * 255f);
        int sr = (src >> 16) & 0xFF;
        int sg = (src >> 8) & 0xFF;
        int sb = src & 0xFF;
        int dr = (dst >> 16) & 0xFF;
        int dg = (dst >> 8) & 0xFF;
        int db = dst & 0xFF;
        int r = Math.round((sr * s + dr * d * (1f - s)) / oa);
        int g = Math.round((sg * s + dg * d * (1f - s)) / oa);
        int b = Math.round((sb * s + db * d * (1f - s)) / oa);
        return (outA << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : Math.min(v, 255);
    }

    private static int[] decodeFrame(byte[] frameData, int width, int height, int bitDepth, int colorType,
                                     int[] palette) throws IOException {
        int channels = switch (colorType) {
            case 0, 3 -> 1;
            case 2 -> 3;
            case 4 -> 2;
            case 6 -> 4;
            default -> throw new IOException("unsupported color type " + colorType);
        };
        int bitsPerPixel = channels * bitDepth;
        int rowBytes = (int) (((long) width * bitsPerPixel + 7) / 8);
        int bpp = Math.max(1, (bitsPerPixel + 7) / 8);
        int expected = (rowBytes + 1) * height;
        byte[] raw = inflate(frameData, expected);
        if (raw.length < expected) throw new IOException("truncated APNG frame data");

        int[] argb = new int[width * height];
        byte[] prev = new byte[rowBytes];
        byte[] cur = new byte[rowBytes];
        int pos = 0;
        for (int y = 0; y < height; y++) {
            int filter = raw[pos++] & 0xFF;
            for (int i = 0; i < rowBytes; i++) {
                int x = raw[pos++] & 0xFF;
                int a = i >= bpp ? (cur[i - bpp] & 0xFF) : 0;
                int b = prev[i] & 0xFF;
                int c = i >= bpp ? (prev[i - bpp] & 0xFF) : 0;
                int v = switch (filter) {
                    case 0 -> x;
                    case 1 -> x + a;
                    case 2 -> x + b;
                    case 3 -> x + ((a + b) >> 1);
                    case 4 -> x + paeth(a, b, c);
                    default -> throw new IOException("bad PNG filter " + filter);
                };
                cur[i] = (byte) (v & 0xFF);
            }
            convertRow(cur, width, bitDepth, colorType, palette, argb, y * width);
            byte[] t = prev;
            prev = cur;
            cur = t;
        }
        return argb;
    }

    private static int paeth(int a, int b, int c) {
        int p = a + b - c;
        int pa = Math.abs(p - a);
        int pb = Math.abs(p - b);
        int pc = Math.abs(p - c);
        if (pa <= pb && pa <= pc) return a;
        if (pb <= pc) return b;
        return c;
    }

    private static void convertRow(byte[] row, int width, int bitDepth, int colorType, int[] palette,
                                   int[] out, int outOff) {
        if (bitDepth == 8) {
            switch (colorType) {
                case 6 -> {
                    for (int i = 0; i < width; i++) {
                        int o = i * 4;
                        int a = row[o + 3] & 0xFF;
                        out[outOff + i] = (a << 24) | ((row[o] & 0xFF) << 16) | ((row[o + 1] & 0xFF) << 8) | (row[o + 2] & 0xFF);
                    }
                    return;
                }
                case 2 -> {
                    for (int i = 0; i < width; i++) {
                        int o = i * 3;
                        out[outOff + i] = 0xFF000000 | ((row[o] & 0xFF) << 16) | ((row[o + 1] & 0xFF) << 8) | (row[o + 2] & 0xFF);
                    }
                    return;
                }
                case 4 -> {
                    for (int i = 0; i < width; i++) {
                        int v = row[i * 2] & 0xFF;
                        out[outOff + i] = ((row[i * 2 + 1] & 0xFF) << 24) | (v << 16) | (v << 8) | v;
                    }
                    return;
                }
                case 0 -> {
                    for (int i = 0; i < width; i++) {
                        int v = row[i] & 0xFF;
                        out[outOff + i] = 0xFF000000 | (v << 16) | (v << 8) | v;
                    }
                    return;
                }
                case 3 -> {
                    for (int i = 0; i < width; i++) {
                        int idx = row[i] & 0xFF;
                        out[outOff + i] = idx < palette.length ? palette[idx] : 0;
                    }
                    return;
                }
            }
        }
        if (bitDepth == 16) {
            switch (colorType) {
                case 6 -> {
                    for (int i = 0; i < width; i++) {
                        int o = i * 8;
                        int a = row[o + 6] & 0xFF;
                        out[outOff + i] = (a << 24) | ((row[o] & 0xFF) << 16) | ((row[o + 2] & 0xFF) << 8) | (row[o + 4] & 0xFF);
                    }
                    return;
                }
                case 2 -> {
                    for (int i = 0; i < width; i++) {
                        int o = i * 6;
                        out[outOff + i] = 0xFF000000 | ((row[o] & 0xFF) << 16) | ((row[o + 2] & 0xFF) << 8) | (row[o + 4] & 0xFF);
                    }
                    return;
                }
                case 4 -> {
                    for (int i = 0; i < width; i++) {
                        int v = row[i * 4] & 0xFF;
                        out[outOff + i] = ((row[i * 4 + 2] & 0xFF) << 24) | (v << 16) | (v << 8) | v;
                    }
                    return;
                }
                case 0 -> {
                    for (int i = 0; i < width; i++) {
                        int v = row[i * 2] & 0xFF;
                        out[outOff + i] = 0xFF000000 | (v << 16) | (v << 8) | v;
                    }
                    return;
                }
            }
        }
        // 低位深（1/2/4 位）：只有灰度或索引色
        int maxVal = (1 << bitDepth) - 1;
        for (int i = 0; i < width; i++) {
            int bitOffset = i * bitDepth;
            int byteIndex = bitOffset >> 3;
            int shift = 8 - bitDepth - (bitOffset & 7);
            int v = (row[byteIndex] & 0xFF) >> shift & maxVal;
            if (colorType == 3) {
                out[outOff + i] = v < palette.length ? palette[v] : 0;
            } else {
                int g = Math.round(v * 255f / maxVal);
                out[outOff + i] = 0xFF000000 | (g << 16) | (g << 8) | g;
            }
        }
    }

    private static byte[] inflate(byte[] src, int expected) throws IOException {
        Inflater inf = new Inflater();
        inf.setInput(src);
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(expected, 256));
        byte[] buf = new byte[8192];
        try {
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n > 0) {
                    out.write(buf, 0, n);
                } else if (inf.needsInput() || inf.needsDictionary()) {
                    break;
                }
            }
        } catch (DataFormatException e) {
            throw new IOException("inflate failed: " + e.getMessage(), e);
        } finally {
            inf.end();
        }
        return out.toByteArray();
    }

    private static int readInt(byte[] d, int p) {
        return ((d[p] & 0xFF) << 24) | ((d[p + 1] & 0xFF) << 16) | ((d[p + 2] & 0xFF) << 8) | (d[p + 3] & 0xFF);
    }

    private static int readShort(byte[] d, int p) {
        return ((d[p] & 0xFF) << 8) | (d[p + 1] & 0xFF);
    }
}
