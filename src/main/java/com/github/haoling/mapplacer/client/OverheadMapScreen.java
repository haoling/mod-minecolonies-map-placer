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
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import org.lwjgl.glfw.GLFW;

/**
 * 真上から見た地図。プレイヤーの周囲の、読み込み済みの地表を、マップの色で描く。
 *
 * <p>操作: ホイールで拡大縮小、右ドラッグで移動、左クリックで建物の位置（中心）を決める、
 * R で建物の向きを回す、U/J で幅、I/K で奥行きを変える（建物の大きさは、いまは仮の値）。
 */
public class OverheadMapScreen extends Screen {
    /** プレイヤーを中心にした、片側の範囲（ブロック）。 */
    private static final int RADIUS = 128;

    private static final int SIZE = RADIUS * 2;
    /** 1ブロックを何ピクセルで描くか（GUI のピクセル）。 */
    private static final int[] ZOOMS = {1, 2, 3, 4, 6, 8, 12, 16};

    private static final ResourceLocation TEXTURE_ID =
            ResourceLocation.fromNamespaceAndPath(MapPlacer.MOD_ID, "overhead_map");

    private DynamicTexture texture;
    /** テクスチャの左上に当たるブロック座標。 */
    private int texX;

    private int texZ;
    private int zoomIndex = 3;
    /** 表示窓の左上に当たるブロック座標（小数）。 */
    private double originX;

    private double originZ;
    private int left;
    private int top;
    private int viewPx;

    private BlockPos selected;
    /** 建物の仮の大きさ（ブロック）と、向き（0〜3、90度ずつ）。 */
    private int bw = 16;

    private int bd = 16;
    /** 建物の仮の高さ（ブロック）。 */
    private int bh = 10;
    private int rotation;
    /** ビルドツールで選んだ設計図（無ければ null で、仮の大きさを使う）。 */
    private BlueprintLink.Info bp;

    public OverheadMapScreen() {
        super(Component.translatable("screen.mapplacer.title"));
    }

    private int zoom() {
        return ZOOMS[zoomIndex];
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        BlockPos p = mc.player.blockPosition();
        texX = p.getX() - RADIUS;
        texZ = p.getZ() - RADIUS;
        viewPx = Math.min(height - 50, (int) (width * 0.6));
        left = 10;
        top = 24;
        if (texture == null) {
            texture = new DynamicTexture(new NativeImage(SIZE, SIZE, false));
            texture.setFilter(false, false); // 拡大してもぼやけないように、ドットのまま
            mc.getTextureManager().register(TEXTURE_ID, texture);
            originX = p.getX() - visibleBlocks() / 2.0;
            originZ = p.getZ() - visibleBlocks() / 2.0;
        }
        redraw(mc.level);
        bp = BlueprintLink.current();
        if (bp != null && selected == null) {
            selected = bp.center();
            originX = selected.getX() - visibleBlocks() / 2.0;
            originZ = selected.getZ() - visibleBlocks() / 2.0;
        }
        clampOrigin();
    }

    /** 設計図があるときは、変更をすぐ、ワールドのプレビューに反映する。 */
    private void syncPreview() {
        if (bp != null && selected != null) {
            BlueprintLink.apply(selected);
            bp = BlueprintLink.current();
        }
    }

    private int visibleBlocks() {
        return Math.min(SIZE, viewPx / zoom());
    }

    private void clampOrigin() {
        int v = visibleBlocks();
        originX = Mth.clamp(originX, texX, texX + SIZE - v);
        originZ = Mth.clamp(originZ, texZ, texZ + SIZE - v);
    }

    /** 周囲の地表を、画像に描き直す。 */
    private void redraw(Level level) {
        NativeImage image = texture.getPixels();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int pz = 0; pz < SIZE; pz++) {
            for (int px = 0; px < SIZE; px++) {
                image.setPixelRGBA(px, pz, colorAt(level, pos, texX + px, texZ + pz));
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

    /** 建物の、向きを入れた大きさ（東西 x 南北）。 */
    private int footX() {
        return bp != null ? bp.sizeX() : (rotation % 2 == 0) ? bw : bd;
    }

    private int footZ() {
        return bp != null ? bp.sizeZ() : (rotation % 2 == 0) ? bd : bw;
    }

    private int height3() {
        return bp != null ? bp.sizeY() : bh;
    }

    /** 建物の一番下の Y。設計図があるときは、アンカーと地面の調整を考える。 */
    private int baseY() {
        return bp != null ? selected.getY() + bp.groundOffset() - bp.anchorY() : selected.getY();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick); // 背景とウィジェットを先に描く
        bp = BlueprintLink.current();
        g.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        int z = zoom();
        int v = visibleBlocks();
        int ox = (int) Math.floor(originX);
        int oz = (int) Math.floor(originZ);
        g.enableScissor(left, top, left + viewPx, top + viewPx);
        g.fill(left, top, left + viewPx, top + viewPx, 0xFF000000);
        g.blit(TEXTURE_ID, left, top, v * z, v * z, (float) (ox - texX), (float) (oz - texZ), v, v, SIZE, SIZE);
        // プレイヤー
        BlockPos pp = Minecraft.getInstance().player.blockPosition();
        int px = left + (pp.getX() - ox) * z;
        int pz = top + (pp.getZ() - oz) * z;
        g.fill(px - 2, pz - 2, px + Math.max(3, z), pz + Math.max(3, z), 0xFFFF0000);
        // 建物の外形
        if (selected != null) {
            int x0 = selected.getX() - footX() / 2;
            int z0 = selected.getZ() - footZ() / 2;
            int sx0 = left + (x0 - ox) * z;
            int sz0 = top + (z0 - oz) * z;
            int sx1 = sx0 + footX() * z;
            int sz1 = sz0 + footZ() * z;
            g.fill(sx0, sz0, sx1, sz1, 0x60FFFF00);
            g.renderOutline(sx0, sz0, sx1 - sx0, sz1 - sz0, 0xFFFFFF00);
            // 向きの印: 「北」側の辺を太くする。向き0は北が上
            int edge = Math.max(2, z / 2);
            if (bp == null) switch (rotation) {
                case 0 -> g.fill(sx0, sz0, sx1, sz0 + edge, 0xFFFF8000);
                case 1 -> g.fill(sx1 - edge, sz0, sx1, sz1, 0xFFFF8000);
                case 2 -> g.fill(sx0, sz1 - edge, sx1, sz1, 0xFFFF8000);
                default -> g.fill(sx0, sz0, sx0 + edge, sz1, 0xFFFF8000);
            }
        }
        g.disableScissor();
        renderSection(g);
        String info =
                selected == null
                        ? "左クリック: 位置を決める  右ドラッグ: 移動  ホイール: 拡大縮小  R: 回転  ↑↓: 高さ  （ビルドツールで建物を選ぶと、本物の大きさになる）"
                        : "X="
                                + selected.getX()
                                + " 足元Y="
                                + selected.getY()
                                + " Z="
                                + selected.getZ()
                                + "   大きさ "
                                + footX()
                                + "x"
                                + footZ()
                                + "x"
                                + height3()
                                + (bp != null ? " [" + bp.name() + "]  変更はすぐプレビューに反映。Enter か Esc で閉じる" : "")
                                + "  向き "
                                + (rotation * 90)
                                + "度   (1ブロック="
                                + z
                                + "px)";
        g.drawString(font, info, left, top + viewPx + 6, 0xFFFFFF);
    }


    /** 横の断面図（東西方向、南から見た図）。選んだ Z の線で地面を切った形と、建物の高さを見せる。 */
    private void renderSection(GuiGraphics g) {
        // 地図の右隣に小さく置く。横は、選んだ位置の X を真ん中にした範囲。
        int sx = left + viewPx + 12;
        int sw = Math.min(width - sx - 10, 260);
        int sh = Math.min(viewPx / 3, 110);
        int top = this.top;
        if (sw < 60) {
            return;
        }
        int z = zoom();
        g.fill(sx, top, sx + sw, top + sh, 0xFF101828);
        g.drawString(font, "断面（南から見た図、Z を固定）", sx, top + sh + 3, 0xAAAAAA);
        if (selected == null) {
            return;
        }
        Level level = Minecraft.getInstance().level;
        int cols = Math.min(sw / z, 4096);
        int ox = selected.getX() - cols / 2;
        int sz = selected.getZ();
        // 縦は、足元の高さが真ん中に来るように並べる。
        int yTop = baseY() + (sh / z) / 2;
        g.enableScissor(sx, top, sx + sw, top + sh);
        for (int i = 0; i < cols; i++) {
            int x = ox + i;
            if (!loaded(level, x, sz)) {
                continue;
            }
            int h = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, sz); // 地表の1つ上
            int c = 0xFF808080;
            int tx = x - texX;
            int tz = sz - texZ;
            if (tx >= 0 && tx < SIZE && tz >= 0 && tz < SIZE) {
                int abgr = texture.getPixels().getPixelRGBA(tx, tz);
                c = 0xFF000000 | ((abgr & 0xFF) << 16) | (abgr & 0xFF00) | ((abgr >> 16) & 0xFF);
            }
            int ys = top + (yTop - h) * z; // 地表の上面の、画面上の位置
            g.fill(sx + i * z, ys, sx + (i + 1) * z, top + sh, c);
            g.fill(sx + i * z, ys + z, sx + (i + 1) * z, top + sh, 0xFF000000 | ((c >> 1) & 0x7F7F7F)); // 地中は暗く
        }
        // 建物（足元 Y から高さ bh）。横は、真上の図と同じ X の範囲
        int bx0 = sx + (selected.getX() - footX() / 2 - ox) * z;
        int bx1 = bx0 + footX() * z;
        int by1 = top + (yTop - baseY()) * z;
        int by0 = by1 - height3() * z;
        g.fill(bx0, by0, bx1, by1, 0x60FFFF00);
        g.renderOutline(bx0, by0, bx1 - bx0, by1 - by0, 0xFFFFFF00);
        g.disableScissor();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && inView(mx, my)) {
            int x = (int) Math.floor(originX) + (int) Math.floor((mx - left) / zoom());
            int zz = (int) Math.floor(originZ) + (int) Math.floor((my - top) / zoom());
            Level level = Minecraft.getInstance().level;
            int y = loaded(level, x, zz) ? level.getHeight(Heightmap.Types.WORLD_SURFACE, x, zz) : 0;
            selected = new BlockPos(x, y, zz);
            syncPreview();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private boolean inView(double mx, double my) {
        return mx >= left && mx < left + viewPx && my >= top && my < top + viewPx;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 1 || button == 2) {
            originX -= dx / zoom();
            originZ -= dy / zoom();
            clampOrigin();
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (inView(mx, my) && scrollY != 0) {
            // マウスの位置のブロックが動かないように、拡大縮小する。
            double bx = originX + (mx - left) / zoom();
            double bz = originZ + (my - top) / zoom();
            zoomIndex = Mth.clamp(zoomIndex + (scrollY > 0 ? 1 : -1), 0, ZOOMS.length - 1);
            originX = bx - (mx - left) / zoom();
            originZ = bz - (my - top) / zoom();
            clampOrigin();
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scancode, int mods) {
        switch (key) {
            case GLFW.GLFW_KEY_R -> {
                if (bp != null) {
                    BlueprintLink.rotate();
                    bp = BlueprintLink.current();
                    syncPreview();
                } else {
                    rotation = (rotation + 1) % 4;
                }
            }
            case GLFW.GLFW_KEY_M -> {
                if (bp != null) {
                    BlueprintLink.mirror();
                    bp = BlueprintLink.current();
                    syncPreview();
                }
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                onClose();
            }
            case GLFW.GLFW_KEY_U -> bw = Math.min(64, bw + 1);
            case GLFW.GLFW_KEY_J -> bw = Math.max(1, bw - 1);
            case GLFW.GLFW_KEY_I -> bd = Math.min(64, bd + 1);
            case GLFW.GLFW_KEY_K -> bd = Math.max(1, bd - 1);
            case GLFW.GLFW_KEY_T -> bh = Math.min(96, bh + 1);
            case GLFW.GLFW_KEY_G -> bh = Math.max(1, bh - 1);
            case GLFW.GLFW_KEY_UP -> {
                if (selected != null) {
                    selected = selected.above();
                    syncPreview();
                }
            }
            case GLFW.GLFW_KEY_DOWN -> {
                if (selected != null) {
                    selected = selected.below();
                    syncPreview();
                }
            }
            default -> {
                return super.keyPressed(key, scancode, mods);
            }
        }
        return true;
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
