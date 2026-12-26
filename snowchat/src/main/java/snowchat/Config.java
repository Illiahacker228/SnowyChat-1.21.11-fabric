package snowchat;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    public enum Strength {
        LIGHT("лёгкий", 70, 9), MEDIUM("средний", 200, 18), HEAVY("сильный", 500, 32);
        final String title;
        final int flakes;
        final float maxSnow;
        Strength(String title, int flakes, float maxSnow) {
            this.title = title;
            this.flakes = flakes;
            this.maxSnow = maxSnow;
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
