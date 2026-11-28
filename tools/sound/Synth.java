import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Процедурный синтез голосов зверей и амбиента Canopy.
 * Пишет 16-битные WAV в tools/sound/out/, дальше ffmpeg гонит их в ogg.
 * Все сэмплы оригинальные — чистый синтез, ноль заимствований.
 */
public final class Synth {
    static final int SR = 44100;

    /** Буфер сэмплов -1..1. */
    static final class Buf {
        float[] d;
        int len = 0;

        Buf(double seconds) {
            d = new float[(int) (seconds * SR) + SR / 2];
        }

        void put(int i, float v) {
            if (i >= 0 && i < d.length) {
                d[i] += v;
                if (i >= len) len = i + 1;
            }
        }

        float at(int i) {
            return i >= 0 && i < len ? d[i] : 0;
        }

        /** Нормализация до пика 0.92. */
        void normalize() {
            float peak = 0;
            for (int i = 0; i < len; i++) peak = Math.max(peak, Math.abs(d[i]));
            if (peak > 0) {
                float k = 0.92f / peak;
                for (int i = 0; i < len; i++) d[i] *= k;
            }
        }
    }

    // ---------- примитивы ----------

    static double sr() { return SR; }

    /** Огибающая амплитуды: attack-decay-sustain-release по сегментам (время в сек, уровень 0..1). */
    static final class Env {
        final double[][] pts;
        Env(double[][] pts) { this.pts = pts; }

        double at(double t) {
            if (t <= pts[0][0]) return pts[0][1];
            for (int i = 1; i < pts.length; i++) {
                if (t <= pts[i][0]) {
                    double span = pts[i][0] - pts[i - 1][0];
                    double f = span <= 0 ? 1 : (t - pts[i - 1][0]) / span;
                    // плавная интерполяция, звучит натуральнее линейной
                    f = f * f * (3 - 2 * f);
                    return pts[i - 1][1] + (pts[i][1] - pts[i - 1][1]) * f;
                }
            }
            return pts[pts.length - 1][1];
        }
    }

    /** Осциллятор с огибающей высоты: частота в Гц по времени. */
    interface Pitch {
        double hz(double t);
    }

    static Pitch constant(double hz) {
        return t -> hz;
    }

    /** Глиссандо от f0 до f1 по экспоненте (натуральное для голосов). */
    static Pitch glide(double f0, double f1, double dur) {
        return t -> {
            double f = Math.min(1, t / dur);
            return f0 * Math.pow(f1 / f0, f);
        };
    }

    /** Тон с частотной модуляцией: carrier modulated by modulator — основа звериных голосов.
     *  Высота дрожит и подмешан выдох, иначе чирп звучит как лазер из приставки. */
    static void fmTone(Buf buf, double t0, double dur, Pitch carrier, double modRatio, double modIndex,
                       Env amp, double phase0, Random rng) {
        int start = (int) (t0 * SR);
        int n = (int) (dur * SR);
        double cp = phase0, mp = 0;
        double jitter = 0, jitterTarget = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / SR;
            if (i % 70 == 0) jitterTarget = (rng.nextDouble() - 0.5) * 0.06;
            jitter += (jitterTarget - jitter) * 0.03;
            double hz = carrier.hz(t) * (1 + jitter);
            double modHz = hz * modRatio;
            mp += 2 * Math.PI * modHz / SR;
            double mod = Math.sin(mp) * modIndex;
            cp += 2 * Math.PI * hz / SR;
            double breath = rng.nextGaussian() * 0.07 * amp.at(t);
            float v = (float) (Math.sin(cp + mod) * amp.at(t) + breath);
            buf.put(start + i, v);
        }
    }

    /** Голосовой тон крупного зверя: неровная глотка + резонатор глотки/пасти.
     *  Ретро-привкус давала идеальная периодичность — тут высота дрожит, как у живой связки. */
    static void growlTone(Buf buf, double t0, double dur, Pitch pitch, double tremRate, double tremDepth,
                          double noiseMix, Env amp, Random rng) {
        growlToneF(buf, t0, dur, pitch, tremRate, tremDepth, noiseMix, amp, rng, 0, 1.0);
    }

    static void growlToneF(Buf buf, double t0, double dur, Pitch pitch, double tremRate, double tremDepth,
                           double noiseMix, Env amp, Random rng, double formantHz, double formantGain) {
        int start = (int) (t0 * SR);
        int n = (int) (dur * SR);
        double cp = rng.nextDouble() * 6.28, tp = 0;
        double lp = 0;
        // медленный случайный дрейф высоты — главный враг «8-битности»
        double jitter = 0, jitterTarget = 0;
        // формантный резонатор (state variable bandpass)
        double fl = 0, fb = 0;
        double ff = formantHz > 0 ? 2 * Math.sin(Math.PI * formantHz / SR) : 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / SR;
            if (i % 90 == 0) jitterTarget = (rng.nextDouble() - 0.5) * 0.055;
            jitter += (jitterTarget - jitter) * 0.02;
            double hz = pitch.hz(t) * (1 + jitter);
            tp += 2 * Math.PI * (tremRate * (1 + jitter * 2)) / SR;
            double trem = 1 - tremDepth * (0.5 + 0.5 * Math.sin(tp));
            cp += 2 * Math.PI * hz / SR;
            // глоточный импульс: насыщенные низкие гармоники, затухающий верх — не пила в лоб
            double ph = cp / (2 * Math.PI);
            double tone = Math.sin(cp) * 0.62
                    + Math.sin(cp * 2) * 0.26
                    + Math.sin(cp * 3) * 0.14
                    + Math.sin(cp * 0.5) * 0.10;
            tone = Math.tanh(tone * 1.25);
            double nz = rng.nextGaussian();
            lp += 0.12 * (nz - lp);
            double v = (tone * (1 - noiseMix) + lp * 2.2 * noiseMix) * trem * amp.at(t);
            if (ff > 0) {
                fl += ff * fb;
                double fh = v - fl - fb / 1.1;
                fb += ff * fh;
                v = v * (1 - formantGain) + fb * 2.0 * formantGain;
            }
            buf.put(start + i, (float) v);
        }
    }

    /** Шипение/шум с bandpass-характером: центральная частота и добротность. */
    static void noiseHiss(Buf buf, double t0, double dur, double centerHz, double q, Env amp, Random rng) {
        int start = (int) (t0 * SR);
        int n = (int) (dur * SR);
        // state variable filter
        double low = 0, band = 0;
        double f = 2 * Math.sin(Math.PI * centerHz / SR);
        for (int i = 0; i < n; i++) {
            double t = (double) i / SR;
            double in = rng.nextGaussian() * 0.6;
            low += f * band;
            double high = in - low - band / q;
            band += f * high;
            buf.put(start + i, (float) (band * 2.4 * amp.at(t)));
        }
    }

    /** Короткий удар-тык (низкий) — для вокала гориллы. */
    static void thump(Buf buf, double t0, double hz, double decaySec, Env amp, Random rng) {
        int start = (int) (t0 * SR);
        int n = (int) (decaySec * 4 * SR);
        double cp = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / SR;
            double f = hz * Math.pow(0.55, t / decaySec); // падение тона как в мембране
            cp += 2 * Math.PI * f / SR;
            double env = Math.exp(-t / decaySec);
            double nz = rng.nextGaussian() * 0.25 * Math.exp(-t / (decaySec * 0.3));
            buf.put(start + i, (float) ((Math.sin(cp) * env + nz) * amp.at(t)));
        }
    }

    // ---------- голоса ----------

    /** Ягуар: низкое кашкающее рычание — серия коротких толчков-рыков. */
    static Buf jaguarAmbient(Random rng) {
        Buf b = new Buf(2.6);
        int pulses = 3 + rng.nextInt(2);
        double t = 0.08;
        for (int p = 0; p < pulses; p++) {
            double dur = 0.28 + rng.nextDouble() * 0.12;
            growlTone(b, t, dur, glide(95 + rng.nextInt(15), 70, dur), 24 + rng.nextInt(8), 0.55, 0.45,
                    new Env(new double[][]{{0, 0}, {0.03, 1}, {dur * 0.7, 0.85}, {dur, 0}}), rng);
            t += dur + 0.1 + rng.nextDouble() * 0.08;
        }
        b.normalize();
        return b;
    }

    static Buf jaguarHurt(Random rng) {
        Buf b = new Buf(0.9);
        growlTone(b, 0.02, 0.55, glide(190, 120, 0.55), 30, 0.4, 0.3,
                new Env(new double[][]{{0, 0}, {0.02, 1}, {0.35, 0.7}, {0.55, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf jaguarDeath(Random rng) {
        Buf b = new Buf(2.0);
        growlTone(b, 0.03, 1.6, glide(160, 45, 1.6), 20, 0.65, 0.5,
                new Env(new double[][]{{0, 0}, {0.05, 1}, {0.7, 0.9}, {1.6, 0}}), rng);
        b.normalize();
        return b;
    }

    /** Обезьяна: серия «ук-ук-ук» — FM-чирпы с быстрым подъёмом-срывом. */
    static Buf monkeyAmbient(Random rng) {
        Buf b = new Buf(2.2);
        int chirps = 3 + rng.nextInt(3);
        double t = 0.06;
        for (int c = 0; c < chirps; c++) {
            double dur = 0.09 + rng.nextDouble() * 0.05;
            double f0 = 700 + rng.nextInt(250);
            fmTone(b, t, dur, glide(f0 * 1.5, f0, dur), 2.8, 1.5,
                    new Env(new double[][]{{0, 0}, {0.015, 1}, {dur, 0}}), 0, rng);
            t += dur + 0.07 + rng.nextDouble() * 0.1;
        }
        b.normalize();
        return b;
    }

    static Buf monkeyHurt(Random rng) {
        Buf b = new Buf(0.6);
        fmTone(b, 0.02, 0.3, glide(1500, 700, 0.3), 2.2, 2.2,
                new Env(new double[][]{{0, 0}, {0.012, 1}, {0.3, 0}}), 0, rng);
        b.normalize();
        return b;
    }

    static Buf monkeyDeath(Random rng) {
        Buf b = new Buf(1.3);
        double t = 0.05;
        for (int c = 0; c < 3; c++) {
            double dur = 0.22 - c * 0.05;
            fmTone(b, t, dur, glide(1100 - c * 200, 500 - c * 120, dur), 2.4, 1.8,
                    new Env(new double[][]{{0, 0}, {0.02, 1 - c * 0.25}, {dur, 0}}), 0, rng);
            t += dur + 0.09;
        }
        b.normalize();
        return b;
    }

    static Buf snakeAmbient(Random rng) {
        Buf b = new Buf(1.8);
        noiseHiss(b, 0.03, 1.5, 5200 + rng.nextInt(1500), 1.1,
                new Env(new double[][]{{0, 0}, {0.1, 1}, {1.0, 0.8}, {1.5, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf snakeHurt(Random rng) {
        Buf b = new Buf(0.7);
        noiseHiss(b, 0.02, 0.5, 4200, 1.4,
                new Env(new double[][]{{0, 0}, {0.02, 1}, {0.5, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf snakeDeath(Random rng) {
        Buf b = new Buf(1.4);
        noiseHiss(b, 0.02, 1.2, 3600, 1.0,
                new Env(new double[][]{{0, 0}, {0.03, 1}, {0.4, 0.6}, {1.2, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf agoutiAmbient(Random rng) {
        Buf b = new Buf(1.4);
        int chirps = 2 + rng.nextInt(2);
        double t = 0.05;
        for (int c = 0; c < chirps; c++) {
            double dur = 0.06 + rng.nextDouble() * 0.04;
            fmTone(b, t, dur, glide(3400 + rng.nextInt(600), 2600, dur), 3.1, 0.8,
                    new Env(new double[][]{{0, 0}, {0.01, 1}, {dur, 0}}), 0, rng);
            t += dur + 0.12 + rng.nextDouble() * 0.15;
        }
        b.normalize();
        return b;
    }

    static Buf agoutiHurt(Random rng) {
        Buf b = new Buf(0.5);
        fmTone(b, 0.02, 0.22, glide(3600, 2200, 0.22), 3.0, 1.4,
                new Env(new double[][]{{0, 0}, {0.01, 1}, {0.22, 0}}), 0, rng);
        b.normalize();
        return b;
    }

    static Buf agoutiDeath(Random rng) {
        Buf b = new Buf(1.0);
        double t = 0.04;
        for (int c = 0; c < 3; c++) {
            fmTone(b, t, 0.16, glide(3000 - c * 500, 1800 - c * 400, 0.16), 3.0, 1.1,
                    new Env(new double[][]{{0, 0}, {0.012, 0.9 - c * 0.25}, {0.16, 0}}), 0, rng);
            t += 0.22;
        }
        b.normalize();
        return b;
    }

    static Buf capybaraAmbient(Random rng) {
        Buf b = new Buf(1.6);
        int notes = 2 + rng.nextInt(2);
        double t = 0.06;
        for (int c = 0; c < notes; c++) {
            double dur = 0.16 + rng.nextDouble() * 0.1;
            growlTone(b, t, dur, glide(430 + rng.nextInt(120), 330, dur), 18, 0.25, 0.25,
                    new Env(new double[][]{{0, 0}, {0.025, 1}, {dur, 0}}), rng);
            t += dur + 0.14 + rng.nextDouble() * 0.12;
        }
        b.normalize();
        return b;
    }

    static Buf capybaraHurt(Random rng) {
        Buf b = new Buf(0.6);
        growlTone(b, 0.02, 0.35, glide(620, 380, 0.35), 22, 0.3, 0.3,
                new Env(new double[][]{{0, 0}, {0.015, 1}, {0.35, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf capybaraDeath(Random rng) {
        Buf b = new Buf(1.3);
        growlTone(b, 0.03, 0.95, glide(480, 180, 0.95), 16, 0.45, 0.35,
                new Env(new double[][]{{0, 0}, {0.04, 1}, {0.5, 0.7}, {0.95, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf tapirAmbient(Random rng) {
        Buf b = new Buf(1.6);
        noiseHiss(b, 0.04, 0.3, 1400, 0.8,
                new Env(new double[][]{{0, 0}, {0.03, 0.9}, {0.3, 0}}), rng);
        fmTone(b, 0.42, 0.55, glide(1350, 750, 0.55), 2.6, 0.7,
                new Env(new double[][]{{0, 0}, {0.04, 1}, {0.4, 0.8}, {0.55, 0}}), 0, rng);
        b.normalize();
        return b;
    }

    static Buf tapirHurt(Random rng) {
        Buf b = new Buf(0.7);
        growlTone(b, 0.02, 0.45, glide(500, 300, 0.45), 25, 0.35, 0.4,
                new Env(new double[][]{{0, 0}, {0.02, 1}, {0.45, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf tapirDeath(Random rng) {
        Buf b = new Buf(1.5);
        growlTone(b, 0.03, 1.1, glide(420, 130, 1.1), 18, 0.5, 0.45,
                new Env(new double[][]{{0, 0}, {0.05, 1}, {0.6, 0.75}, {1.1, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf caimanAmbient(Random rng) {
        Buf b = new Buf(2.8);
        growlTone(b, 0.05, 2.2, glide(68 + rng.nextInt(10), 52, 2.2), 13, 0.7, 0.55,
                new Env(new double[][]{{0, 0}, {0.25, 1}, {1.4, 0.95}, {2.2, 0}}), rng);
        growlTone(b, 0.05, 2.2, glide(34, 27, 2.2), 9, 0.5, 0.2,
                new Env(new double[][]{{0, 0}, {0.3, 0.7}, {2.2, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf caimanHurt(Random rng) {
        Buf b = new Buf(0.9);
        growlTone(b, 0.02, 0.6, glide(130, 80, 0.6), 16, 0.5, 0.5,
                new Env(new double[][]{{0, 0}, {0.03, 1}, {0.6, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf caimanDeath(Random rng) {
        Buf b = new Buf(2.0);
        growlTone(b, 0.03, 1.6, glide(95, 32, 1.6), 12, 0.7, 0.55,
                new Env(new double[][]{{0, 0}, {0.06, 1}, {0.8, 0.8}, {1.6, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf gorillaAmbient(Random rng) {
        Buf b = new Buf(2.2);
        int thumps = 3 + rng.nextInt(3);
        double t = 0.08;
        for (int c = 0; c < thumps; c++) {
            thump(b, t, 130 + rng.nextInt(40), 0.09,
                    new Env(new double[][]{{0, 0.9}}), rng);
            t += 0.16 + rng.nextDouble() * 0.12;
        }
        growlTone(b, t + 0.05, 0.5, glide(170, 120, 0.5), 20, 0.35, 0.3,
                new Env(new double[][]{{0, 0}, {0.03, 0.85}, {0.5, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf gorillaHurt(Random rng) {
        Buf b = new Buf(0.8);
        growlTone(b, 0.02, 0.5, glide(260, 150, 0.5), 24, 0.4, 0.35,
                new Env(new double[][]{{0, 0}, {0.02, 1}, {0.5, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf gorillaDeath(Random rng) {
        Buf b = new Buf(1.8);
        growlTone(b, 0.03, 1.4, glide(200, 70, 1.4), 15, 0.55, 0.45,
                new Env(new double[][]{{0, 0}, {0.05, 1}, {0.7, 0.8}, {1.4, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf toucanAmbient(Random rng) {
        Buf b = new Buf(1.8);
        int calls = 2 + rng.nextInt(2);
        double t = 0.06;
        for (int c = 0; c < calls; c++) {
            double dur = 0.14 + rng.nextDouble() * 0.06;
            double f0 = 640 + rng.nextInt(200);
            growlTone(b, t, dur, glide(f0, f0 * 0.8, dur), 30, 0.5, 0.5,
                    new Env(new double[][]{{0, 0}, {0.012, 1}, {dur, 0}}), rng);
            t += dur + 0.16 + rng.nextDouble() * 0.12;
        }
        b.normalize();
        return b;
    }

    static Buf toucanHurt(Random rng) {
        Buf b = new Buf(0.5);
        growlTone(b, 0.02, 0.3, glide(950, 600, 0.3), 33, 0.45, 0.5,
                new Env(new double[][]{{0, 0}, {0.01, 1}, {0.3, 0}}), rng);
        b.normalize();
        return b;
    }

    static Buf toucanDeath(Random rng) {
        Buf b = new Buf(1.1);
        double t = 0.04;
        for (int c = 0; c < 2; c++) {
            growlTone(b, t, 0.3, glide(800 - c * 250, 420 - c * 150, 0.3), 28, 0.5, 0.5,
                    new Env(new double[][]{{0, 0}, {0.015, 1 - c * 0.3}, {0.3, 0}}), rng);
            t += 0.38;
        }
        b.normalize();
        return b;
    }

    // ---------- вывод ----------

    static void writeWav(Buf buf, Path path) throws IOException {
        int frames = buf.len;
        ByteBuffer bb = ByteBuffer.allocate(44 + frames * 2).order(ByteOrder.LITTLE_ENDIAN);
        bb.putInt(0x46464952);
        bb.putInt(36 + frames * 2);
        bb.putInt(0x45564157);
        bb.putInt(0x20746d66);
        bb.putInt(16);
        bb.putShort((short) 1);
        bb.putShort((short) 1);
        bb.putInt(SR);
        bb.putInt(SR * 2);
        bb.putShort((short) 2);
        bb.putShort((short) 16);
        bb.putInt(0x61746164);
        bb.putInt(frames * 2);
        for (int i = 0; i < frames; i++) {
            float v = Math.max(-1, Math.min(1, buf.d[i]));
            bb.putShort((short) (v * 32767));
        }
        Files.createDirectories(path.getParent());
        Files.write(path, bb.array());
    }

    interface Voice {
        Buf make(Random rng);
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of("tools/sound/out");
        String[] beasts = {"jaguar", "monkey", "snake", "agouti", "capybara", "tapir", "caiman", "gorilla", "toucan"};
        String[] kinds = {"ambient", "hurt", "death"};
        for (String beast : beasts) {
            for (String kind : kinds) {
                Voice voice = resolve(beast, kind);
                int variants = kind.equals("ambient") ? 3 : 1;
                for (int v = 1; v <= variants; v++) {
                    Random rng = new Random(beast.hashCode() * 31 + kind.hashCode() * 7 + v * 101);
                    Buf b = voice.make(rng);
                    writeWav(b, out.resolve(beast + "/" + kind + v + ".wav"));
                    System.out.println("  " + beast + "/" + kind + v);
                }
            }
        }
        System.out.println("synth done");
    }

    static Voice resolve(String beast, String kind) {
        boolean hurt = kind.equals("hurt"), death = kind.equals("death");
        return switch (beast) {
            case "jaguar" -> hurt ? Synth::jaguarHurt : death ? Synth::jaguarDeath : Synth::jaguarAmbient;
            case "monkey" -> hurt ? Synth::monkeyHurt : death ? Synth::monkeyDeath : Synth::monkeyAmbient;
            case "snake" -> hurt ? Synth::snakeHurt : death ? Synth::snakeDeath : Synth::snakeAmbient;
            case "agouti" -> hurt ? Synth::agoutiHurt : death ? Synth::agoutiDeath : Synth::agoutiAmbient;
            case "capybara" -> hurt ? Synth::capybaraHurt : death ? Synth::capybaraDeath : Synth::capybaraAmbient;
            case "tapir" -> hurt ? Synth::tapirHurt : death ? Synth::tapirDeath : Synth::tapirAmbient;
            case "caiman" -> hurt ? Synth::caimanHurt : death ? Synth::caimanDeath : Synth::caimanAmbient;
            case "gorilla" -> hurt ? Synth::gorillaHurt : death ? Synth::gorillaDeath : Synth::gorillaAmbient;
            default -> hurt ? Synth::toucanHurt : death ? Synth::toucanDeath : Synth::toucanAmbient;
        };
    }
}
