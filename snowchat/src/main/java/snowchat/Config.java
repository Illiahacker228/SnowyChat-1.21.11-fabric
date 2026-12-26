package snowchat;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    public enum Strength {
        LIGHT("лёгкий", 30, 9, 2.5F, 1), MEDIUM("средний", 80, 20, 4, 3), HEAVY("сильный", 260, 42, 9, 8);
        final String title;
        final int flakes;
        final float maxSnow;
        final float gain;    // сколько снега даёт одна снежинка
        final float start;   // слой сразу при открытии чата
        Strength(String title, int flakes, float maxSnow, float gain, float start) {
            this.title = title;
            this.flakes = flakes;
            this.maxSnow = maxSnow;
            this.gain = gain;
            this.start = start;
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("snowchat.txt");
    public static Strength strength = Strength.MEDIUM;

    public static void load() {
        try {
            if (Files.exists(FILE)) strength = Strength.valueOf(Files.readString(FILE).trim());
        } catch (Exception e) {
            System.err.println("[snowchat] config: " + e);
        }
    }

    public static void save() {
        try {
            Files.writeString(FILE, strength.name());
        } catch (Exception e) {
            System.err.println("[snowchat] config: " + e);
        }
    }
}
