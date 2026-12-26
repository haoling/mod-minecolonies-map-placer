package com.github.haoling.mapplacer.client;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.blueprints.v1.BlueprintTagUtils;
import com.ldtteam.structurize.storage.rendering.RenderingCache;
import com.ldtteam.structurize.storage.rendering.types.BlueprintPreviewData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.Nullable;

/**
 * Structurize のビルドツールが持つプレビュー（"blueprint"）との接続。
 * ビルドツールで建物を選んでおくと、その大きさと向きを地図に使い、地図で決めた位置を、プレビューに戻せる。
 * Structurize への依存は、このクラスに閉じ込める。
 */
public final class BlueprintLink {
    private static final String KEY = "blueprint";

    /** 地図の描画に必要な、設計図の情報（回転と反転を反映した後の値）。 */
    public record Info(
            String name,
            int sizeX,
            int sizeY,
            int sizeZ,
            int anchorY,
            int groundOffset,
            BlockPos center) {}

    private BlueprintLink() {}

    @Nullable
    private static BlueprintPreviewData data() {
        return RenderingCache.getBlueprintPreviewData(KEY);
    }

    /** 選ばれている設計図が無い（または位置がまだ決まっていない）ときは null。 */
    @Nullable
    public static Info current() {
        BlueprintPreviewData d = data();
        Blueprint bp = d == null ? null : d.getBlueprint();
        if (bp == null) {
            return null;
        }
        BlockPos off = bp.getPrimaryBlockOffset();
        int ground = BlueprintTagUtils.getGroundAnchorOffset(bp, 1) - 1;
        // いまのプレビューの位置から、地図で使う「建物の中心」と「足元の基準 Y」を逆算する（apply の逆）。
        BlockPos pos = d.getPos();
        BlockPos center =
                new BlockPos(
                        pos.getX() - off.getX() + bp.getSizeX() / 2,
                        pos.getY() - ground,
                        pos.getZ() - off.getZ() + bp.getSizeZ() / 2);
        return new Info(
                bp.getFileName(), bp.getSizeX(), bp.getSizeY(), bp.getSizeZ(), off.getY(), ground, center);
    }

    public static void rotate() {
        BlueprintPreviewData d = data();
        if (d != null) {
            d.rotate(Rotation.CLOCKWISE_90);
        }
    }

    public static void mirror() {
        BlueprintPreviewData d = data();
        if (d != null) {
            d.mirror();
        }
    }

    /**
     * 地図で決めた位置（建物の中心の X、Z と、地表の1つ上の Y）を、プレビューに反映する。
     * ビルドツールが、クリックした位置からアンカーの位置を決める手順（地面の高さの調整）と同じにしている。
     */
    public static void apply(BlockPos selected) {
        BlueprintPreviewData d = data();
        Blueprint bp = d == null ? null : d.getBlueprint();
        if (bp == null) {
            return;
        }
        BlockPos off = bp.getPrimaryBlockOffset();
        d.setGroundOffset(0); // これまでの地面の調整を戻してから、位置を置き直す
        d.setPos(
                new BlockPos(
                        selected.getX() - bp.getSizeX() / 2 + off.getX(),
                        selected.getY(),
                        selected.getZ() - bp.getSizeZ() / 2 + off.getZ()));
        d.setGroundOffset(BlueprintTagUtils.getGroundAnchorOffset(bp, 1) - 1);
    }
}
