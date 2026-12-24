package dev.coha;

import com.terraformersmc.modmenu.api.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import static dev.coha.OpenModels.*;
import static dev.coha.Words.t;

public class Menu implements ModMenuApi {
    public ConfigScreenFactory<?> getModConfigScreenFactory() { return Settings::new; }

    static class Settings extends Screen {
        final Screen back;
        boolean listening;
        Settings(Screen parent) {
            super(Component.literal("OpenModels"));
            back=parent;
        }
        void row(int i,String label,Runnable action) {
            row(i,Component.literal(label),action);
        }
        Component toggle(int label,boolean enabled) {
            return Component.literal(t(label)+"  ").append(Component.literal(t(enabled?22:23))
                    .withStyle(enabled?net.minecraft.ChatFormatting.GREEN:net.minecraft.ChatFormatting.RED));
        }
        void row(int i,Component label,Runnable action) {
            addRenderableWidget(Button.builder(label,b->{
                action.run();
                save();
                rebuildWidgets();
            }).bounds(width/2-105,height/2-72+24*i,210,20).build());
        }
        protected void init() {
            row(0,t(18),()->minecraft.gui.setScreen(new Gallery(this)));
            row(1,toggle(15,config.main),()->config.main=!config.main);
            row(2,toggle(16,config.pause),()->config.pause=!config.pause);
            row(3,t(17)+"  "+(listening?"…":key.getTranslatedKeyMessage().getString()),()->listening=true);
            row(4,toggle(24,config.showName),()->{
                config.showName=!config.showName;
                if (profile!=null) Cloud.publish(java.util.Map.copyOf(profile.selected));
            });
            row(5,Component.translatable("gui.done").getString(),this::onClose);
        }
        public boolean keyPressed(KeyEvent event) {
            if (!listening) return super.keyPressed(event);
            key.setKey(event.key()==256?InputConstants.UNKNOWN:InputConstants.getKey(event));
            KeyMapping.resetMapping();
            minecraft.options.save();
            listening=false;
            rebuildWidgets();
            return true;
        }
        public void onClose() { minecraft.gui.setScreen(back); }
    }
}


