package com.breakinblocks.graveless.client.gui;

import com.breakinblocks.graveless.client.gui.ui.Frost;
import com.breakinblocks.graveless.config.GraveAppearance;
import com.breakinblocks.graveless.config.GravelessConfig;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

public class GraveDioramaRenderState implements PictureInPictureRenderState {
    public record View(
            BlockState[] blocks, PlayerModel model, PlayerSkin skin, float yaw, float shiftX, float shiftY) {}

    public record Preview(GraveAppearance appearance, float yaw, float x, float y, float scale) {}

    private final View view;
    private final ScreenRectangle area;
    private final float scale;

    public GraveDioramaRenderState(View view, ScreenRectangle area, float scale) {
        this.view = view;
        this.area = area;
        this.scale = scale;
    }

    public View view() {
        return view;
    }

    public Object key() {
        return List.of(
                view.blocks(),
                view.skin().body().texturePath(),
                view.yaw(),
                view.shiftX(),
                view.shiftY(),
                scale,
                GravelessConfig.CLIENT.graveAppearance.get());
    }

    @Override
    public int x0() {
        return area.left();
    }

    @Override
    public int x1() {
        return area.right();
    }

    @Override
    public int y0() {
        return area.top();
    }

    @Override
    public int y1() {
        return area.bottom();
    }

    @Override
    public float scale() {
        return scale;
    }

    @Override
    public @Nullable ScreenRectangle scissorArea() {
        return null;
    }

    @Override
    public @Nullable ScreenRectangle bounds() {
        return area;
    }

    public static class Framed extends GraveDioramaRenderState {
        private final Frost frost;
        private final Matrix3x2f pose;
        private final ScreenRectangle window;

        public Framed(View view, ScreenRectangle window, float scale, Frost frost, Matrix3x2f pose) {
            this(view, window, window, scale, frost, pose);
        }

        protected Framed(
                View view, ScreenRectangle window, ScreenRectangle area, float scale, Frost frost, Matrix3x2f pose) {
            super(view, area, scale);
            this.window = window;
            this.frost = frost;
            this.pose = pose;
        }

        public Frost frost() {
            return frost;
        }

        public ScreenRectangle window() {
            return window;
        }

        @Override
        public Matrix3x2f pose() {
            return pose;
        }

        @Override
        public ScreenRectangle bounds() {
            return window;
        }
    }

    public static class Blurred extends Framed {
        public static final int SHRINK = 12;

        public Blurred(View view, ScreenRectangle window, float scale, Frost frost, Matrix3x2f pose) {
            super(
                    view,
                    window,
                    new ScreenRectangle(
                            0,
                            0,
                            Mth.positiveCeilDiv(window.width(), SHRINK),
                            Mth.positiveCeilDiv(window.height(), SHRINK)),
                    scale / SHRINK,
                    frost,
                    pose);
        }
    }

    public static class Previews extends GraveDioramaRenderState {
        private final List<Preview> previews;

        public Previews(View view, ScreenRectangle area, List<Preview> previews) {
            super(view, area, 1);
            this.previews = previews;
        }

        public List<Preview> previews() {
            return previews;
        }

        @Override
        public Object key() {
            return List.of(view().skin().body().texturePath(), previews);
        }
    }
}
