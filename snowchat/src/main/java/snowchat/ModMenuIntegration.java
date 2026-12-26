package snowchat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return ConfigScreen::new;
    }

    private static class ConfigScreen extends Screen {
        private final Screen parent;

        ConfigScreen(Screen parent) {
            super(Component.literal("Snow Chat"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            addRenderableWidget(Button.builder(label(), b -> {
                Config.strength = Config.Strength.values()[(Config.strength.ordinal() + 1) % 3];
                b.setMessage(label());
            }).bounds(width / 2 - 100, height / 2 - 24, 200, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Готово"), b -> onClose())
                    .bounds(width / 2 - 100, height / 2 + 4, 200, 20).build());
        }

        private Component label() {
            return Component.literal("Снегопад: " + Config.strength.title);
        }

        @Override
        public void onClose() {
            Config.save();
            minecraft.setScreen(parent);
        }
    }
}
