package com.github.haoling.mapplacer.client;

import com.github.haoling.mapplacer.MapPlacer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** キー操作の登録。M キーで俯瞰マップを開く。 */
@EventBusSubscriber(modid = MapPlacer.MOD_ID, value = Dist.CLIENT)
public final class MapPlacerClient {
    public static final KeyMapping OPEN_MAP =
            new KeyMapping(
                    "key.mapplacer.open_map",
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_M,
                    "key.categories.mapplacer");

    private MapPlacerClient() {}

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_MAP);
    }

    /** ゲームバスのイベント（キーが押されたら画面を開く）。 */
    @EventBusSubscriber(modid = MapPlacer.MOD_ID, value = Dist.CLIENT)
    public static final class Tick {
        private Tick() {}

        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            while (OPEN_MAP.consumeClick()) {
                if (mc.level != null && mc.player != null && mc.screen == null) {
                    mc.setScreen(new OverheadMapScreen());
                }
            }
        }
    }
}
