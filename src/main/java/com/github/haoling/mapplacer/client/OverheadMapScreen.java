package com.github.haoling.mapplacer.client;

import com.github.haoling.mapplacer.MapPlacer;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 真上から見た地図。プレイヤーの周囲の、読み込み済みの地表を、マップの色で描く。
 * クリックした場所の座標と地表の高さを表示する（配置の位置決めの土台）。
 */
public class OverheadMapScreen extends Screen {
    /** プレイヤーを中心にした、片側の範囲（ブロック）。 */
    private static final int RADIUS = 96;

    private static final int SIZE = RADIUS * 2;
    private static final ResourceLocation TEXTURE_ID =
            ResourceLocation.fromNamespaceAndPath(MapPlacer.MOD_ID, "overhead_map");

    private DynamicTexture texture;
    private int centerX;
    private int centerZ;
    private int scale = 1;
    private int left;
    private int top;
    private BlockPos selected;

    public OverheadMapScreen() {
        super(Component.translatable("screen.mapplacer.title"));
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        centerX = mc.player.blockPosition().getX();
        centerZ = mc.player.blockPosition().getZ();
        scale = Math.max(1, (height - 50) / SIZE);
        left = (width - SIZE * scale) / 2;
        top = 30;
        if (texture == null) {
            texture = new DynamicTexture(new NativeImage(SIZE, SIZE, false));
            texture.setFilter(false, false); // 拡大してもぼやけないように、ドットのまま
            mc.getTextureManager().register(TEXTURE_ID, texture);
        }
        redraw(mc.level);
    }

    /** 周囲の地表を、画像に描き直す。 */
    private void redraw(Level level) {
        NativeImage image = texture.getPixels();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int pz = 0; pz < SIZE; pz++) {
            for (int px = 0; px < SIZE; px++) {
                int x = centerX - RADIUS + px;
                int z = centerZ - RADIUS + pz;
                image.setPixelRGBA(px, pz, colorAt(level, pos, x, z));
            }
        }
        texture.upload();
    }

    private static boolean loaded(Level level, int x, int z) {
        return level.hasChunk(x >> 4, z >> 4);
    }

    private static int colorAt(Level level, BlockPos.MutableBlockPos pos, int x, int z) {
        if (!loaded(level, x, z)) {
            return 0xFF303030; // 未読み込みは暗い灰色
        }
        int h = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        pos.set(x, h - 1, z);
        BlockState state = level.getBlockState(pos);
        MapColor color = state.getMapColor(level, pos);
        if (color == MapColor.NONE) {
            return 0xFF303030;
        }
        // 北側の地表と比べて、高いほど明るく、低いほど暗くして起伏を出す。
        int hn = loaded(level, x, z - 1) ? level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z - 1) : h;
        MapColor.Brightness brightness =
                h > hn ? MapColor.Brightness.HIGH : (h < hn ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL);
        return color.calculateRGBColor(brightness);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick); // 背景とウィジェットを先に描く
        g.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        g.blit(TEXTURE_ID, left, top, SIZE * scale, SIZE * scale, 0f, 0f, SIZE, SIZE, SIZE, SIZE);
        // 中心（プレイヤー）
        int cx = left + RADIUS * scale;
        int cy = top + RADIUS * scale;
        g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFF0000);
        if (selected != null) {
            int sx = left + (selected.getX() - (centerX - RADIUS)) * scale;
            int sy = top + (selected.getZ() - (centerZ - RADIUS)) * scale;
            g.fill(sx - 4, sy, sx + 5, sy + 1, 0xFFFFFF00);
            g.fill(sx, sy - 4, sx + 1, sy + 5, 0xFFFFFF00);
            g.drawString(
                    font,
                    "X=" + selected.getX() + " Y=" + selected.getY() + " Z=" + selected.getZ(),
                    left,
                    top + SIZE * scale + 6,
                    0xFFFFFF);
        } else {
            g.drawString(font, "クリックで座標を決める", left, top + SIZE * scale + 6, 0xAAAAAA);
        }
    }

    /** 背景のぼかしを使わず、暗くするだけにする（ぼかしは、あとから描く地図と文字までぼかしてしまう）。 */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xB0000000);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int px = (int) Math.floor((mx - left) / scale);
        int pz = (int) Math.floor((my - top) / scale);
        if (px >= 0 && px < SIZE && pz >= 0 && pz < SIZE) {
            int x = centerX - RADIUS + px;
            int z = centerZ - RADIUS + pz;
            Level level = Minecraft.getInstance().level;
            int y = loaded(level, x, z) ? level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1 : 0;
            selected = new BlockPos(x, y, z);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(TEXTURE_ID);
            texture = null;
        }
    }
}
