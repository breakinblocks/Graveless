package com.breakinblocks.graveless.client.gui;

import com.breakinblocks.graveless.client.GhostClientManager;
import com.breakinblocks.graveless.client.gui.ui.AnimatedFloat;
import com.breakinblocks.graveless.client.gui.ui.Colors;
import com.breakinblocks.graveless.client.gui.ui.Easing;
import com.breakinblocks.graveless.client.gui.ui.Frost;
import com.breakinblocks.graveless.client.gui.ui.Scroll;
import com.breakinblocks.graveless.client.gui.ui.Theme;
import com.breakinblocks.graveless.client.gui.ui.Ui;
import com.breakinblocks.graveless.client.gui.ui.Ui.Variant;
import com.breakinblocks.graveless.client.render.GhostSkins;
import com.breakinblocks.graveless.config.GraveAppearance;
import com.breakinblocks.graveless.config.GravelessConfig;
import com.breakinblocks.graveless.config.ServerSetting;
import com.breakinblocks.graveless.data.BackupState;
import com.breakinblocks.graveless.event.GraveMenuHandlers;
import com.breakinblocks.graveless.net.GravelessNetworking;
import com.breakinblocks.graveless.net.GravelessNetworking.GraveActionPayload;
import com.breakinblocks.graveless.net.GravelessNetworking.GraveSummary;
import com.breakinblocks.graveless.net.GravelessNetworking.PlayerEntry;
import com.breakinblocks.graveless.net.GravelessNetworking.ProfileActionPayload;
import com.breakinblocks.graveless.platform.Services;
import com.breakinblocks.graveless.registry.ModItems;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.joml.Matrix3x2f;

public class GraveBrowserScreen extends Screen {
    private static final int GRID_COLS = 6;
    private static final int SLOT_SIZE = 18;
    private static final int CARD_HEIGHT = 26;
    private static final int CARD_STEP = 30;
    private static final int RAIL_WIDTH = 132;
    private static final long NOTICE_TIME = 4500;
    private static final int CONTROL_WIDTH = 58;

    private enum Sheet {
        ITEMS(126),
        PLAYER(150),
        ACCESS(150),
        GRANT(150),
        BACKUPS(226),
        SETTINGS(210),
        LOOK(200);

        private final int width;

        Sheet(int width) {
            this.width = width;
        }

        private Component title() {
            return Component.translatable("graveless.menu.sheet." + name().toLowerCase(Locale.ROOT));
        }

        private boolean wide() {
            return this == BACKUPS || this == SETTINGS || this == LOOK;
        }
    }

    private record ActiveNotice(Notices.Notice notice, long until, AnimatedFloat shown) {}

    private record DockButton(
            String id, Component label, String icon, Variant variant, boolean enabled, Runnable action) {}

    private UUID ownerId;
    private String ownerName;
    private List<GraveSummary> graves;
    private boolean admin;
    private boolean ownerEnabled;
    private UUID trackedId;
    private List<PlayerEntry> players;
    private List<PlayerEntry> allowed;
    private List<GravelessNetworking.BackupEntry> backups = List.of();
    private boolean backupsLoaded;
    private final Map<UUID, GravelessNetworking.GraveDetailPayload> details = new HashMap<>();
    private final Map<UUID, BlockState[]> dioramaCache = new HashMap<>();
    private final Map<ServerSetting, Integer> pending = new EnumMap<>(ServerSetting.class);
    private final List<ActiveNotice> notices = new ArrayList<>();
    private ServerSetting stepping;
    private UUID selectedId;
    private UUID focusId;
    private boolean confirmDelete;
    private boolean serverTab;
    private int armedBackup = -1;
    private Sheet sheet = Sheet.ITEMS;
    private float dioramaZoom = 1.0F;
    private float dioramaYaw = 225.0F;
    private PlayerModel wideModel;
    private PlayerModel slimModel;
    private EditBox search;

    private final Ui ui = new Ui();
    private Frost frost;
    private final Scroll railScroll = new Scroll();
    private final Scroll gridScroll = new Scroll();
    private final Scroll sheetScroll = new Scroll();
    private final AnimatedFloat opened = new AnimatedFloat(0.96F).easing(Easing.BACK_OUT);
    private final AnimatedFloat slide = new AnimatedFloat(0);
    private final AnimatedFloat focusX = new AnimatedFloat(Float.NaN);
    private float left;
    private float top;
    private float right;
    private float bottom;

    public GraveBrowserScreen(GravelessNetworking.GraveListPayload payload) {
        super(Component.translatable("graveless.menu.title"));
        applyPayload(payload);
        opened.animateTo(1, Theme.SLIDE);
        slide.animateTo(1, Theme.SLIDE);
    }

    private void applyPayload(GravelessNetworking.GraveListPayload payload) {
        this.ownerId = payload.ownerId();
        this.ownerName = payload.ownerName();
        this.graves = new ArrayList<>(payload.graves());
        this.admin = payload.admin();
        this.ownerEnabled = payload.ownerEnabled();
        this.trackedId = payload.trackedId().orElse(null);
        this.players = new ArrayList<>(payload.players());
        this.allowed = new ArrayList<>(payload.allowed());
        payload.focusId().ifPresent(id -> this.focusId = id);
    }

    @Override
    protected void init() {
        super.init();
        left = 5;
        top = 5;
        right = width - 5;
        bottom = height - 5;
        if (wideModel == null) {
            wideModel = new PlayerModel(minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            slimModel = new PlayerModel(minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        String query = search == null ? "" : search.getValue();
        search = new EditBox(font, 0, 0, 100, 10, Component.translatable("graveless.menu.search"));
        search.setBordered(false);
        search.setMaxLength(32);
        search.setTextColor(Theme.TEXT);
        search.setHint(Component.translatable("graveless.menu.search")
                .withStyle(style -> style.withColor(Theme.DIM & 0xFFFFFF)));
        search.setValue(query);
        search.setResponder(value -> sheetScroll.reset());
        search.visible = hasSearch();
        addWidget(search);
        if (focusId != null && findSummary(focusId) != null) {
            select(focusId);
        } else if (selectedId == null && !graves.isEmpty()) {
            select(graves.getFirst().recordId());
        }
        focusId = null;
        revealSelection();
    }

    public void updateFrom(GravelessNetworking.GraveListPayload payload) {
        boolean ownerChanged = !payload.ownerId().equals(ownerId);
        applyPayload(payload);
        confirmDelete = false;
        details.clear();
        dioramaCache.clear();
        if (ownerChanged) {
            selectedId = null;
            railScroll.reset();
            backups = List.of();
            backupsLoaded = false;
            if (sheet != Sheet.SETTINGS && sheet != Sheet.LOOK) {
                openSheet(Sheet.ITEMS);
            }
        } else if (selectedId != null && findSummary(selectedId) == null) {
            selectedId = null;
        }
        if (focusId != null && findSummary(focusId) != null) {
            if (!focusId.equals(selectedId)) {
                gridScroll.reset();
            }
            selectedId = focusId;
        }
        focusId = null;
        if (selectedId == null && !graves.isEmpty()) {
            select(graves.getFirst().recordId());
        } else if (selectedId != null) {
            requestDetail(selectedId);
        }
        revealSelection();
    }

    public void receiveDetail(GravelessNetworking.GraveDetailPayload payload) {
        details.put(payload.recordId(), payload);
    }

    public void receiveBackups(GravelessNetworking.BackupListPayload payload) {
        if (payload.ownerId().equals(ownerId)) {
            backups = new ArrayList<>(payload.backups());
            backupsLoaded = true;
            armedBackup = -1;
        }
    }

    public void receiveSettings() {
        pending.keySet().removeIf(setting -> setting != stepping);
    }

    public void addNotice(Notices.Notice notice) {
        while (notices.size() > 1) {
            notices.removeFirst();
        }
        AnimatedFloat shown = new AnimatedFloat(0);
        shown.animateTo(1, Theme.SLIDE);
        notices.add(new ActiveNotice(notice, Util.getMillis() + NOTICE_TIME, shown));
    }

    private GraveSummary findSummary(UUID id) {
        for (GraveSummary summary : graves) {
            if (summary.recordId().equals(id)) {
                return summary;
            }
        }
        return null;
    }

    private GraveSummary selected() {
        return selectedId == null ? null : findSummary(selectedId);
    }

    private boolean viewingSelf() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getUUID().equals(ownerId);
    }

    private boolean canDelete() {
        return admin || viewingSelf();
    }

    private UUID effectiveTrackedId() {
        if (trackedId != null && findSummary(trackedId) != null) {
            return trackedId;
        }
        return graves.isEmpty() ? null : graves.getFirst().recordId();
    }

    private void select(UUID id) {
        selectedId = id;
        gridScroll.reset();
        confirmDelete = false;
        requestDetail(id);
    }

    private void requestDetail(UUID id) {
        if (!details.containsKey(id)) {
            send(new GravelessNetworking.GraveDetailRequestPayload(ownerId, id));
        }
    }

    private static void send(CustomPacketPayload payload) {
        Services.NETWORK.sendToServer(payload);
    }

    private void act(int action) {
        if (selectedId != null) {
            send(new GraveActionPayload(ownerId, selectedId, action));
        }
    }

    private void profile(int action, Optional<UUID> target) {
        send(new ProfileActionPayload(action, target));
    }

    private Runnable clicked(Runnable action) {
        return () -> {
            Minecraft.getInstance()
                    .getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            action.run();
        };
    }

    private boolean hasSearch() {
        return sheet == Sheet.PLAYER || sheet == Sheet.GRANT;
    }

    private void openSheet(Sheet next) {
        if (next != sheet) {
            slide.set(0);
            slide.animateTo(1, Theme.SLIDE);
        }
        sheet = next;
        sheetScroll.reset();
        armedBackup = -1;
        confirmDelete = false;
        pending.clear();
        if (search != null) {
            search.setValue("");
            search.visible = hasSearch();
            setFocused(hasSearch() ? search : null);
        }
        if (next == Sheet.BACKUPS) {
            send(new GravelessNetworking.BackupListRequestPayload(ownerId));
        }
    }

    private void toggleSheet(Sheet next) {
        openSheet(sheet == next ? Sheet.ITEMS : next);
    }

    private void revealSelection() {
        for (int i = 0; i < graves.size(); i++) {
            if (graves.get(i).recordId().equals(selectedId)) {
                railScroll.measure(graves.size() * CARD_STEP - 4, railHeight());
                railScroll.reveal(i * CARD_STEP, i * CARD_STEP + CARD_HEIGHT);
                return;
            }
        }
    }

    private float railHeight() {
        return bottom - top - 64;
    }

    private float sheetWidth() {
        return Math.min(sheet.width, right - left - 12);
    }

    private float sheetLeft() {
        return right - 6 - sheetWidth();
    }

    private boolean sheetShown() {
        return sheet != Sheet.ITEMS || !graves.isEmpty();
    }

    private boolean railShown() {
        return !graves.isEmpty() && (!sheetShown() || sheetLeft() >= left + 6 + RAIL_WIDTH + 8);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTicks) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTicks);
        ui.begin(graphics, mouseX, mouseY);
        frost = new Frost(ui.unit());
        float scale = opened.get();
        graphics.pose().pushMatrix();
        graphics.pose().translate(width / 2.0F, height / 2.0F);
        graphics.pose().scale(scale, scale);
        graphics.pose().translate(-width / 2.0F, -height / 2.0F);

        ui.fill(left, top, right - left, bottom - top, Theme.PANEL, Theme.WINDOW);
        drawDiorama();
        ui.vignette(left, top, right - left, bottom - top, Theme.PANEL, Theme.VIGNETTE);
        ui.ring(left, top, right - left, bottom - top, Theme.PANEL, Theme.BORDER);

        if (graves.isEmpty()) {
            drawEmpty();
        } else {
            if (railShown()) {
                drawRail();
            }
            drawWhere();
            if (!sheet.wide()) {
                drawDock();
            }
        }
        drawOwner();
        drawToolbar();
        if (sheetShown()) {
            drawSheet(mouseX, mouseY, partialTicks);
        }
        drawNotices();
        graphics.pose().popMatrix();
        ui.end();
    }

    private void drawDiorama() {
        ui.region(
                "diorama",
                left,
                top,
                right - left,
                bottom - top,
                null,
                (mx, my, dx, dy) -> dioramaYaw = (dioramaYaw + (float) dx * 1.5F) % 360.0F,
                false);
        float from = railShown() ? left + RAIL_WIDTH + 6 : left;
        float to = sheetShown() ? sheetLeft() : right;
        float center = (from + to) / 2;
        if (Float.isNaN(focusX.target())) {
            focusX.set(center);
        }
        float centerX = focusX.follow(center, Theme.SLIDE);
        BlockState[] blocks = selected() == null ? null : dioramaBlocks(selectedId);
        if (blocks == null) {
            return;
        }
        PlayerSkin skin = GhostSkins.get(ownerId, ownerName);
        ScreenRectangle window = new ScreenRectangle((int) left, (int) top, (int) (right - left), (int) (bottom - top));
        float scale = (bottom - top) / 24.0F * dioramaZoom;
        GraveDioramaRenderState.View view = new GraveDioramaRenderState.View(
                blocks, modelFor(skin), skin, dioramaYaw, (centerX - (left + right) / 2) / scale, 8 / scale);
        Matrix3x2f pose = new Matrix3x2f(ui.graphics().pose());
        ui.graphics()
                .guiRenderState
                .addPicturesInPictureState(new GraveDioramaRenderState.Framed(view, window, scale, frost, pose));
        ui.graphics()
                .guiRenderState
                .addPicturesInPictureState(new GraveDioramaRenderState.Blurred(view, window, scale, frost, pose));
    }

    private PlayerModel modelFor(PlayerSkin skin) {
        return skin.model() == PlayerModelType.SLIM ? slimModel : wideModel;
    }

    private BlockState[] dioramaBlocks(UUID recordId) {
        BlockState[] cached = dioramaCache.get(recordId);
        if (cached != null) {
            return cached;
        }
        GravelessNetworking.GraveDetailPayload detail = details.get(recordId);
        int total = GraveMenuHandlers.TERRAIN_SIZE * GraveMenuHandlers.TERRAIN_SIZE * GraveMenuHandlers.TERRAIN_HEIGHT;
        if (detail == null || detail.terrain().size() < total) {
            return null;
        }
        BlockState[] blocks = new BlockState[total];
        for (int i = 0; i < total; i++) {
            blocks[i] = Block.stateById(detail.terrain().get(i));
        }
        dioramaCache.put(recordId, blocks);
        return blocks;
    }

    private void card(float x, float y, float w, float h) {
        ui.region("panel", x, y, w, h, null);
        ui.glass(frost, x, y, w, h, Theme.PANEL, Theme.CARD, Theme.BORDER);
    }

    private void drawEmpty() {
        float w = Math.min(210, right - left - 20);
        float x = sheetShown() ? left + 6 : (left + right - w) / 2;
        if (sheetShown() && x + w > sheetLeft() - 6) {
            return;
        }
        float y = (top + bottom) / 2 - 46;
        card(x, y, w, 92);
        float bob = Mth.sin(Util.getMillis() / 480.0F) * 1.5F;
        ui.item(new ItemStack(ModItems.SPIRIT_COMPASS.get()), x + w / 2 - 16, y + 9 + bob, 32, false);
        boolean self = viewingSelf();
        ui.textCentered(
                self
                        ? Component.translatable("graveless.menu.empty")
                        : Component.translatable("graveless.menu.empty_other", ownerName),
                x + w / 2,
                y + 54,
                w - 12,
                Theme.TEXT);
        Component hint = Component.translatable(self ? "graveless.menu.empty.hint" : "graveless.menu.empty_other.hint");
        ui.textCentered(hint, x + w / 2, y + 67, w - 12, Theme.DIM);
    }

    private void drawOwner() {
        Component name = Component.literal(ownerName);
        float chip = 8 + 12 + font.width(name) + (admin ? 12 : 0);
        float x = left + 6;
        float y = top + 6;
        card(x, y, chip + 25, 20);
        ui.item(new ItemStack(ModItems.SPIRIT_COMPASS.get()), x + 5, y + 4, 12, false);
        float chipX = x + 21;
        float hover = ui.anim("owner", ui.hot("owner"));
        ui.fill(chipX, y + 4, chip, 12, 6, Colors.lerp(hover, Theme.BUTTON, Theme.BUTTON_HOVER));
        ui.ring(chipX, y + 4, chip, 12, 6, sheet == Sheet.PLAYER ? Theme.PRIMARY : Theme.BORDER);
        ui.head(GhostSkins.get(ownerId, ownerName), chipX + 5, y + 6);
        ui.text(name, chipX + 16, y + 6, Theme.TEXT);
        if (admin) {
            ui.icon("chevron_down", chipX + chip - 12, y + 6, Theme.DIM);
            ui.region("owner", chipX, y + 4, chip, 12, clicked(() -> toggleSheet(Sheet.PLAYER)));
            if (ui.hot("owner")) {
                ui.tip(Component.translatable("graveless.menu.view_player"));
            }
        }
    }

    private void drawToolbar() {
        boolean self = viewingSelf();
        int count = 2 + (self ? 1 : 0) + (admin ? 1 : 0);
        float w = count * 16 + 6;
        float x = right - 6 - w;
        float y = top + 6;
        float toolbarX = x;
        card(x, y, w, 20);
        x += 4;
        if (self) {
            tool("access", x, "lock", sheet == Sheet.ACCESS || sheet == Sheet.GRANT, () -> toggleSheet(Sheet.ACCESS));
            x += 16;
        }
        if (admin) {
            tool("backups", x, "copy", sheet == Sheet.BACKUPS, () -> toggleSheet(Sheet.BACKUPS));
            x += 16;
        }
        tool("settings", x, "gear", sheet == Sheet.SETTINGS || sheet == Sheet.LOOK, () -> toggleSheet(Sheet.SETTINGS));
        tool("close", x + 16, "close", false, this::onClose);

        if (!self) {
            return;
        }
        Component label = Component.translatable("graveless.menu.keep_items");
        float ownerRight = left + 6 + 57 + font.width(ownerName);
        boolean labelled = toolbarX - 4 - (font.width(label) + 38) > ownerRight;
        float keepW = labelled ? font.width(label) + 38 : 32;
        float keepX = toolbarX - 4 - keepW;
        card(keepX, y, keepW, 20);
        if (labelled) {
            ui.text(label, keepX + 7, y + 6, ownerEnabled ? Theme.TEXT : Theme.DIM);
        }
        ui.toggle(
                "keep",
                keepX + keepW - 26,
                y + 5,
                ownerEnabled,
                clicked(() -> profile(ProfileActionPayload.ACTION_TOGGLE_ENABLED, Optional.empty())));
        if (ui.hot("keep")) {
            ui.tip(Component.translatable(
                    ownerEnabled ? "graveless.menu.keep_items.on" : "graveless.menu.keep_items.off"));
        }
    }

    private void tool(String id, float x, String icon, boolean active, Runnable action) {
        if (active) {
            ui.fill(x, top + 9, 14, 14, Theme.CONTROL, Theme.SELECTION);
        }
        ui.button(
                "tool/" + id,
                x,
                top + 9,
                14,
                null,
                icon,
                Variant.GHOST,
                true,
                Component.translatable("graveless.menu.tool." + id),
                clicked(action));
    }

    private void drawRail() {
        float x = left + 6;
        float y = top + 31;
        float h = railHeight();
        float content = graves.size() * CARD_STEP - 4;
        UUID tracked = viewingSelf() ? effectiveTrackedId() : null;
        float rowY = ui.beginScroll(railScroll, x, y, RAIL_WIDTH + 4, h, content);
        for (GraveSummary summary : graves) {
            if (rowY + CARD_HEIGHT > y && rowY < y + h) {
                drawCard(summary, x, rowY, summary.recordId().equals(tracked));
            }
            rowY += CARD_STEP;
        }
        ui.endScroll("rail", railScroll, x + RAIL_WIDTH + 5, y, h);
    }

    private void drawCard(GraveSummary summary, float x, float y, boolean tracked) {
        String id = "grave/" + summary.recordId();
        boolean current = summary.recordId().equals(selectedId);
        float chosen = ui.anim(id + "/on", current);
        float hover = ui.anim(id, ui.hot(id));
        float cardX = x + 3 * chosen;
        int fill = Colors.lerp(chosen, Colors.lerp(hover, Theme.CARD, 0xB8304154), Theme.SELECTED);
        ui.glass(frost, cardX, y, RAIL_WIDTH, CARD_HEIGHT, 5, fill, Colors.lerp(chosen, Theme.BORDER, Theme.PRIMARY));
        ui.fill(cardX + 7, y + 10, 6, 6, 3, dimensionColor(summary));
        float textX = cardX + 19;
        float room = RAIL_WIDTH - 24 - (tracked ? 15 : 0);
        ui.textFit(GraveText.cause(summary.cause(), ownerName), textX, y + 4, room, Theme.TEXT);
        ui.textFit(GraveText.ago(summary.epochMillis(), summary.gameTime()), textX, y + 14, room, Theme.DIM);
        if (tracked) {
            ui.item(
                    new ItemStack(ModItems.SPIRIT_COMPASS.get()),
                    cardX + RAIL_WIDTH - 17,
                    y + (CARD_HEIGHT - 12) / 2.0F,
                    12,
                    false);
        }
        ui.region(id, cardX, y, RAIL_WIDTH, CARD_HEIGHT, clicked(() -> select(summary.recordId())));
        if (ui.hot(id)) {
            ui.tip(List.of(
                    Component.literal(summary.cause()),
                    dimmed(GraveText.timestamp(summary.epochMillis(), summary.gameTime())),
                    dimmed(Component.translatable("graveless.menu.tooltip_items", summary.itemCount(), summary.xp())),
                    dimmed(GraveText.dimension(summary.pos().dimension().identifier()))));
        }
    }

    private static Component dimmed(Component text) {
        return text.copy().withStyle(style -> style.withColor(Theme.DIM & 0xFFFFFF));
    }

    private static int dimensionColor(GraveSummary summary) {
        return switch (summary.pos().dimension().identifier().toString()) {
            case "minecraft:overworld" -> 0xFF6FCF6A;
            case "minecraft:the_nether" -> 0xFFE0593E;
            case "minecraft:the_end" -> 0xFFD9C8FF;
            default -> Theme.PRIMARY;
        };
    }

    private void drawWhere() {
        GraveSummary summary = selected();
        if (sheet != Sheet.ITEMS || summary == null || !notices.isEmpty()) {
            return;
        }
        float from = left + 6 + RAIL_WIDTH + 6;
        float room = sheetLeft() - 6 - from;
        Component position = GraveText.position(summary.pos().pos());
        Component distance = distanceText(summary);
        float w = Math.max(font.width(position), font.width(distance)) + 16;
        if (w > room) {
            return;
        }
        float x = from + (room - w) / 2;
        card(x, top + 33, w, 25);
        ui.textCentered(position, x + w / 2, top + 37, w, Theme.TEXT);
        ui.textCentered(distance, x + w / 2, top + 47, w, Theme.DIM);
    }

    private Component distanceText(GraveSummary summary) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null
                || mc.level == null
                || !mc.level.dimension().equals(summary.pos().dimension())) {
            return GraveText.dimension(summary.pos().dimension().identifier());
        }
        double dist =
                mc.player.position().distanceTo(Vec3.atCenterOf(summary.pos().pos()));
        return Component.translatable("graveless.menu.blocks_away", (int) dist);
    }

    private void drawDock() {
        GraveSummary summary = selected();
        if (summary == null) {
            return;
        }
        Component question = Component.translatable("graveless.menu.delete.ask", summary.itemCount());
        List<DockButton> buttons = confirmDelete ? confirmButtons() : dockButtons();
        if (buttons.isEmpty()) {
            return;
        }
        float room = sheetLeft() - left - 12;
        float asking = confirmDelete ? font.width(question) + 8 : 0;
        boolean compact = !confirmDelete && dockWidth(buttons, false) > room;
        float buttonsW = dockWidth(buttons, compact);
        float w = Math.min(room, buttonsW + asking);
        float x = left + 6 + (room - w) / 2;
        float y = bottom - 28;
        card(x, y, w, 22);
        x += 4;
        if (confirmDelete) {
            float questionRoom = w - buttonsW - 4;
            ui.textFit(question, x + 2, y + 7, questionRoom, Theme.NEGATIVE);
            x += questionRoom + 4;
        }
        for (DockButton button : buttons) {
            boolean iconOnly = button.label() == null || (compact && button.icon() != null);
            Component label = iconOnly ? null : button.label();
            float buttonW = ui.buttonWidth(label, button.icon());
            Component tip = button.label() == null
                    ? Component.translatable("graveless.menu.delete.tip")
                    : iconOnly ? button.label() : null;
            ui.button(
                    "dock/" + button.id(),
                    x,
                    y + 4,
                    buttonW,
                    label,
                    button.icon(),
                    button.variant(),
                    button.enabled(),
                    tip,
                    clicked(button.action()));
            x += buttonW + 3;
        }
    }

    private float dockWidth(List<DockButton> buttons, boolean compact) {
        float w = 5;
        for (DockButton button : buttons) {
            w += ui.buttonWidth(compact && button.icon() != null ? null : button.label(), button.icon()) + 3;
        }
        return w;
    }

    private List<DockButton> confirmButtons() {
        return List.of(
                new DockButton(
                        "keep",
                        Component.translatable("graveless.menu.button.keep"),
                        null,
                        Variant.NORMAL,
                        true,
                        () -> confirmDelete = false),
                new DockButton(
                        "confirm",
                        Component.translatable("graveless.menu.button.delete"),
                        null,
                        Variant.DANGER,
                        true,
                        () -> {
                            confirmDelete = false;
                            act(GraveActionPayload.ACTION_DELETE);
                        }));
    }

    private List<DockButton> dockButtons() {
        List<DockButton> buttons = new ArrayList<>();
        if (viewingSelf()) {
            boolean tracking = selectedId.equals(effectiveTrackedId());
            buttons.add(new DockButton(
                    "track",
                    Component.translatable(tracking ? "graveless.menu.button.tracking" : "graveless.menu.button.track"),
                    tracking ? "check" : "star",
                    tracking ? Variant.NORMAL : Variant.PRIMARY,
                    !tracking,
                    () -> act(GraveActionPayload.ACTION_TRACK)));
        }
        if (admin) {
            buttons.add(new DockButton(
                    "teleport",
                    Component.translatable("graveless.menu.button.teleport"),
                    "home",
                    Variant.NORMAL,
                    true,
                    () -> {
                        act(GraveActionPayload.ACTION_TELEPORT);
                        onClose();
                    }));
            buttons.add(new DockButton(
                    "restore",
                    Component.translatable("graveless.menu.button.restore"),
                    "arrow_up",
                    Variant.NORMAL,
                    true,
                    () -> act(GraveActionPayload.ACTION_RESTORE)));
        }
        if (canDelete()) {
            buttons.add(
                    new DockButton("delete", null, "trash", Variant.GHOST_DANGER, true, () -> confirmDelete = true));
        }
        return buttons;
    }

    private void drawSheet(int mouseX, int mouseY, float partialTicks) {
        float shown = slide.get();
        float w = sheetWidth();
        float x = ui.snap(sheetLeft() + 14 * (1 - shown));
        float y = top + 31;
        float h = bottom - 6 - y;
        ui.alpha(shown);
        ui.region("panel", x, y, w, h, null);
        ui.glass(frost, x, y, w, h, Theme.PANEL, sheet == Sheet.ITEMS ? Theme.CARD : Theme.SHEET, Theme.BORDER);
        float innerX = x + 6;
        float innerW = w - 12;
        GraveSummary summary = selected();
        if (sheet == Sheet.ITEMS) {
            ui.text(sheet.title(), innerX, y + 6, Theme.TEXT);
            if (summary != null) {
                Component count = Component.literal(String.format(Locale.ROOT, "%,d", summary.itemCount()));
                ui.text(count, innerX + innerW - font.width(count), y + 6, Theme.DIM);
            }
        } else {
            ui.textFit(sheet.title(), innerX, y + 7, innerW - 18, Theme.TEXT);
            Sheet back = sheet == Sheet.LOOK ? Sheet.SETTINGS : sheet == Sheet.GRANT ? Sheet.ACCESS : Sheet.ITEMS;
            ui.button(
                    "sheet/back",
                    x + w - 18,
                    y + 4,
                    14,
                    null,
                    "chevron_right",
                    Variant.GHOST,
                    true,
                    Component.translatable("graveless.menu.back"),
                    clicked(() -> openSheet(back)));
        }
        float bodyY = y + (sheet == Sheet.ITEMS ? 19 : 22);
        float bodyH = y + h - 6 - bodyY;
        switch (sheet) {
            case ITEMS -> drawItems(innerX, bodyY, innerW, bodyH, summary, mouseX, mouseY);
            case PLAYER ->
                drawPlayers(
                        innerX,
                        searchField(innerX, bodyY, innerW, mouseX, mouseY, partialTicks),
                        innerW,
                        bodyY + bodyH,
                        filtered(players),
                        null,
                        null,
                        entry -> {
                            openSheet(Sheet.ITEMS);
                            if (!entry.id().equals(ownerId)) {
                                send(new GravelessNetworking.GraveViewRequestPayload(entry.id()));
                            }
                        });
            case ACCESS -> drawAccess(innerX, bodyY, innerW, bodyH);
            case GRANT -> {
                List<PlayerEntry> candidates = accessCandidates();
                float listY = searchField(innerX, bodyY, innerW, mouseX, mouseY, partialTicks);
                if (candidates.isEmpty()) {
                    ui.textCentered(
                            Component.translatable("graveless.menu.no_players"),
                            innerX + innerW / 2,
                            listY + 10,
                            innerW,
                            Theme.DIM);
                } else {
                    drawPlayers(innerX, listY, innerW, bodyY + bodyH, filtered(candidates), "plus", null, entry -> {
                        openSheet(Sheet.ACCESS);
                        profile(ProfileActionPayload.ACTION_ALLOW, Optional.of(entry.id()));
                    });
                }
            }
            case BACKUPS -> drawBackups(innerX, bodyY, innerW, bodyH);
            case SETTINGS -> drawSettings(innerX, bodyY, innerW, bodyH);
            case LOOK -> drawLooks(innerX, bodyY, innerW, bodyH);
        }
        ui.alpha(1);
    }

    private void drawItems(float x, float y, float w, float h, GraveSummary summary, int mouseX, int mouseY) {
        if (summary == null) {
            return;
        }
        GravelessNetworking.GraveDetailPayload detail = details.get(selectedId);
        List<ItemStack> items = detail == null ? List.of() : detail.items();
        boolean takeable = canTake(summary);
        float gridH = Math.max(SLOT_SIZE, h - 19);
        int viewRows = Math.max(1, (int) Math.ceil(gridH / SLOT_SIZE));
        int rows = Math.max((int) (gridH / SLOT_SIZE), (items.size() + GRID_COLS - 1) / GRID_COLS);
        float gridY = ui.beginScroll(gridScroll, x, y, GRID_COLS * SLOT_SIZE, gridH, rows * SLOT_SIZE);
        int firstRow = (int) (gridScroll.get() / SLOT_SIZE);
        int lastRow = Math.min(rows, firstRow + viewRows + 1);
        for (int index = firstRow * GRID_COLS; index < lastRow * GRID_COLS; index++) {
            float slotX = x + index % GRID_COLS * SLOT_SIZE;
            float slotY = gridY + index / GRID_COLS * SLOT_SIZE;
            boolean filled = index < items.size();
            float hover = filled ? ui.anim("slot/" + index, ui.hot("slot/" + index)) : 0;
            float strength = filled ? 1 : 0.45F;
            ui.fill(
                    slotX,
                    slotY,
                    17,
                    17,
                    Theme.SLOT_RADIUS,
                    Colors.multiplyAlpha(Colors.lerp(hover, Theme.SLOT, 0x607DD3FC), strength));
            ui.ring(
                    slotX,
                    slotY,
                    17,
                    17,
                    Theme.SLOT_RADIUS,
                    Colors.multiplyAlpha(Colors.lerp(hover, Theme.SLOT_BORDER, Theme.PRIMARY), strength));
        }
        for (int index = firstRow * GRID_COLS; index < Math.min(items.size(), lastRow * GRID_COLS); index++) {
            String id = "slot/" + index;
            int slot = index;
            float slotX = x + index % GRID_COLS * SLOT_SIZE;
            float slotY = gridY + index / GRID_COLS * SLOT_SIZE;
            ItemStack stack = items.get(index);
            ui.item(stack, slotX + 0.5F, slotY + 0.5F - ui.anim(id, ui.hot(id)), 16, true);
            ui.region(id, slotX, slotY, SLOT_SIZE, SLOT_SIZE, () -> takeItem(slot));
            if (ui.hot(id)) {
                ui.tip(() -> drawItemTip(stack, takeable, mouseX, mouseY));
            }
        }
        ui.endScroll("grid", gridScroll, x + w - 3, y, gridH);
        if (detail == null) {
            drawLoading(x, y, w, gridH);
        }

        float xpY = y + h - 14;
        float pulse = 0.5F + 0.5F * Mth.sin(Util.getMillis() / 320.0F);
        ui.fill(x + 1, xpY + 3, 7, 7, 3.5F, Colors.lerp(pulse, 0xFF6CB82A, 0xFF9BF23C));
        ui.fill(x + 2.5F, xpY + 4.5F, 2.5F, 2.5F, 1.2F, 0xB0F4FFB0);
        Component button = Component.translatable("graveless.menu.button.claim_xp");
        float buttonW = Math.min(ui.buttonWidth(button, null), 66);
        Component xp = Component.translatable(
                "graveless.menu.xp",
                Component.literal(String.format(Locale.ROOT, "%,d", summary.xp()))
                        .withStyle(style -> style.withColor(Theme.XP & 0xFFFFFF)));
        ui.textFit(xp, x + 12, xpY + 3, w - buttonW - 15, Theme.TEXT);
        ui.button(
                "xp",
                x + w - buttonW,
                xpY,
                buttonW,
                button,
                null,
                Variant.NORMAL,
                summary.xp() > 0 && takeable,
                summary.xp() > 0 && !takeable ? Component.translatable("graveless.menu.xp_far") : null,
                clicked(() -> act(GraveActionPayload.ACTION_CLAIM_XP)));
    }

    private void takeItem(int index) {
        GraveSummary summary = selected();
        if (minecraft.hasShiftDown() && summary != null && canTake(summary)) {
            clicked(() -> send(new GravelessNetworking.GraveExtractPayload(ownerId, selectedId, index)))
                    .run();
        }
    }

    private void drawItemTip(ItemStack stack, boolean takeable, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, stack));
        lines.add(Component.translatable(takeable ? "graveless.menu.extract_hint" : "graveless.menu.extract_far")
                .withStyle(style -> style.withColor((takeable ? Theme.PRIMARY : Theme.DIM) & 0xFFFFFF)));
        ui.graphics().setTooltipForNextFrame(font, lines, stack.getTooltipImage(), mouseX, mouseY);
    }

    private void drawLoading(float x, float y, float w, float h) {
        float centerX = x + w / 2;
        float centerY = y + h / 2;
        Component label = Component.translatable("graveless.menu.loading");
        int lines = ui.lines(label, w - 8);
        float textY = centerY + 2;
        ui.fill(centerX - 35, centerY - 8, 70, 3, 1.5F, Theme.TRACK);
        float travel = Util.getMillis() % 1100 / 1100.0F;
        float from = Mth.clamp(-30 + travel * 100, 0, 70);
        float to = Mth.clamp(travel * 100, 0, 70);
        ui.fill(centerX - 35 + from, centerY - 8, to - from, 3, 1.5F, Theme.PRIMARY);
        if (lines == 1) {
            ui.textCentered(label, centerX, textY, w, Theme.TEXT);
        } else {
            ui.paragraph(label, x + 4, textY, w - 8, Theme.TEXT);
        }
    }

    private float searchField(float x, float y, float w, int mouseX, int mouseY, float partialTicks) {
        ui.fill(x, y, w, 14, Theme.CONTROL, Theme.INSET);
        ui.ring(x, y, w, 14, Theme.CONTROL, search.isFocused() ? Theme.PRIMARY : Theme.BORDER);
        ui.icon("search", x + 4, y + 3, Theme.DIM);
        search.setX(Math.round(x + 16));
        search.setY(Math.round(y + 3));
        search.setWidth(Math.round(w - 20));
        ui.region("search", x, y, w, 14, () -> setFocused(search));
        search.extractRenderState(ui.graphics(), mouseX, mouseY, partialTicks);
        return y + 18;
    }

    private List<PlayerEntry> filtered(List<PlayerEntry> entries) {
        String query = search.getValue().trim().toLowerCase(Locale.ROOT);
        return entries.stream()
                .filter(entry -> entry.name().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private List<PlayerEntry> accessCandidates() {
        Minecraft mc = Minecraft.getInstance();
        UUID self = mc.player == null ? null : mc.player.getUUID();
        List<PlayerEntry> out = new ArrayList<>();
        for (PlayerEntry entry : players) {
            if (entry.id().equals(self)) {
                continue;
            }
            boolean already = allowed.stream().anyMatch(a -> a.id().equals(entry.id()));
            if (!already) {
                out.add(entry);
            }
        }
        return out;
    }

    private void drawPlayers(
            float x,
            float y,
            float w,
            float end,
            List<PlayerEntry> entries,
            String icon,
            Component tip,
            Consumer<PlayerEntry> action) {
        if (entries.isEmpty()) {
            ui.textCentered(Component.translatable("graveless.menu.no_match"), x + w / 2, y + 10, w, Theme.DIM);
            return;
        }
        float h = end - y;
        float content = entries.size() * 15 - 1;
        float rowY = ui.beginScroll(sheetScroll, x, y, w - 5, h, content);
        float rowW = sheetScroll.max() > 0 ? w - 5 : w;
        for (PlayerEntry entry : entries) {
            if (rowY + 14 > y && rowY < end) {
                String id = "player/" + entry.id();
                boolean current = sheet == Sheet.PLAYER && entry.id().equals(ownerId);
                float hover = ui.anim(id, ui.hot(id));
                if (current) {
                    ui.fill(x, rowY, rowW, 14, Theme.CONTROL, Theme.SELECTION);
                }
                ui.fill(x, rowY, rowW, 14, Theme.CONTROL, Colors.multiplyAlpha(Theme.BUTTON, hover));
                ui.head(GhostSkins.get(entry.id(), entry.name()), x + 5, rowY + 3);
                ui.textFit(
                        Component.literal(entry.name()),
                        x + 18,
                        rowY + 3,
                        rowW - 34,
                        current ? Theme.PRIMARY : Theme.TEXT);
                String mark = current ? "check" : icon;
                if (mark != null) {
                    ui.icon(mark, x + rowW - 13, rowY + 3, current ? Theme.PRIMARY : Theme.DIM);
                }
                ui.region(id, x, rowY, rowW, 14, clicked(() -> action.accept(entry)));
                if (tip != null && ui.hot(id)) {
                    ui.tip(tip);
                }
            }
            rowY += 15;
        }
        ui.endScroll("list", sheetScroll, x + w - 3, y, h);
    }

    private void drawAccess(float x, float y, float w, float h) {
        float footY = y + h - 14;
        if (allowed.isEmpty()) {
            float centerY = y + (h - 14) / 2 - 24;
            ui.icon("lock", x + w / 2 - 4, centerY, Theme.PRIMARY);
            Component heading = Component.translatable("graveless.menu.access_empty");
            float next = centeredLines(heading, x, centerY + 14, w, Theme.TEXT) + 3;
            centeredLines(Component.translatable("graveless.menu.access_empty.hint"), x, next, w, Theme.DIM);
        } else {
            drawPlayers(
                    x,
                    y,
                    w,
                    footY - 5,
                    allowed,
                    "close",
                    Component.translatable("graveless.menu.revoke_hint"),
                    entry -> profile(ProfileActionPayload.ACTION_DENY, Optional.of(entry.id())));
        }
        Component clear = Component.translatable("graveless.menu.button.access_clear");
        Component add = Component.translatable("graveless.menu.button.access_add");
        float addW = Math.min(ui.buttonWidth(add, "plus"), w * 0.6F);
        ui.button(
                "access/clear",
                x,
                footY,
                Math.min(ui.buttonWidth(clear, null), w - addW - 4),
                clear,
                null,
                Variant.GHOST_DANGER,
                !allowed.isEmpty(),
                null,
                clicked(() -> profile(ProfileActionPayload.ACTION_CLEAR, Optional.empty())));
        ui.button(
                "access/add",
                x + w - addW,
                footY,
                addW,
                add,
                "plus",
                Variant.PRIMARY,
                true,
                null,
                clicked(() -> openSheet(Sheet.GRANT)));
    }

    private float centeredLines(Component text, float x, float y, float w, int color) {
        for (var line : font.split(text, (int) w)) {
            ui.text(line, x + (w - font.width(line)) / 2, y, color);
            y += 10;
        }
        return y;
    }

    private void drawBackups(float x, float y, float w, float h) {
        if (backups.isEmpty()) {
            if (backupsLoaded) {
                ui.textCentered(
                        Component.translatable("graveless.menu.backups_empty"), x + w / 2, y + 12, w, Theme.DIM);
            } else {
                drawLoading(x, y, w, h);
            }
            return;
        }
        float rowY = ui.beginScroll(sheetScroll, x, y, w - 5, h, backups.size() * 27 - 2);
        float rowW = sheetScroll.max() > 0 ? w - 5 : w;
        for (int i = 0; i < backups.size(); i++) {
            if (rowY + 25 > y && rowY < y + h) {
                drawBackup(backups.get(i), i, x, rowY, rowW);
            }
            rowY += 27;
        }
        ui.endScroll("list", sheetScroll, x + w - 3, y, h);
    }

    private void drawBackup(GravelessNetworking.BackupEntry entry, int index, float x, float y, float w) {
        String id = "backup/" + index;
        boolean armed = index == armedBackup;
        ui.fill(
                x,
                y,
                w,
                25,
                Theme.CONTROL,
                armed ? Theme.SELECTION : Colors.lerp(ui.anim(id, ui.hot(id)), 0x0CFFFFFF, Theme.BUTTON));
        float textW = w - 12;
        if (entry.state() != BackupState.UNKNOWN) {
            Component label = entry.state().label(entry.itemCount(), entry.liveItems());
            boolean partial = entry.state() == BackupState.LIVE && entry.liveItems() < entry.itemCount();
            int color =
                    switch (entry.state()) {
                        case LIVE -> partial ? Theme.WARNING : Theme.POSITIVE;
                        case DELETED, OVERFLOW -> Theme.NEGATIVE;
                        default -> Theme.DIM;
                    };
            float tagW = ui.tagWidth(label);
            ui.tag(label, x + w - tagW - 5, y + 7, color);
            textW -= tagW + 5;
        }
        BlockPos pos = entry.pos().pos();
        ui.textFit(
                armed
                        ? Component.translatable("graveless.menu.revive_confirm")
                        : GraveText.timestamp(entry.epochMillis(), entry.gameTime()),
                x + 6,
                y + 4,
                textW,
                armed ? Theme.PRIMARY : Theme.TEXT);
        ui.textFit(
                Component.translatable(
                        "graveless.menu.backup_line", entry.itemCount(), pos.getX(), pos.getY(), pos.getZ()),
                x + 6,
                y + 14,
                textW,
                Theme.DIM);
        ui.region(id, x, y, w, 25, clicked(() -> {
            if (armedBackup == index) {
                send(new GravelessNetworking.BackupRevivePayload(ownerId, entry.fileName()));
                armedBackup = -1;
            } else {
                armedBackup = index;
            }
        }));
    }

    private void drawSettings(float x, float y, float w, float h) {
        Component mine = Component.translatable("graveless.menu.settings.client");
        Component server = Component.translatable("graveless.menu.settings.server");
        boolean onServer = serverTab && admin;
        float mineW = font.width(mine) + 16;
        float serverW = font.width(server) + 16;
        ui.fill(x, y, mineW + serverW + 2, 14, 7, Theme.INSET);
        tab("tab/client", mine, x + 1, y + 1, mineW, !onServer, true, () -> serverTab = false);
        tab("tab/server", server, x + 1 + mineW, y + 1, serverW, onServer, admin, () -> serverTab = true);

        float listY = y + 18;
        float listH = h - 18;
        float rowW = w - 6;
        float rowY =
                ui.beginScroll(sheetScroll, x, listY, rowW, listH, onServer ? serverHeight(rowW) : clientHeight(rowW));
        if (onServer) {
            heading("graveless.configuration.section.graveless.general", x, rowY);
            rowY += 14;
            for (ServerSetting setting : ServerSetting.values()) {
                if (setting == ServerSetting.WARD_ENABLED) {
                    heading("graveless.configuration.section.graveless.protection", x, rowY);
                    rowY += 14;
                }
                rowY = serverRow(setting, x, rowY, rowW);
            }
        } else {
            rowY = appearanceRow(x, rowY, rowW);
            rowY = clientRow("show_beam", GravelessConfig.CLIENT.showBeam, x, rowY, rowW);
            rowY = clientRow("use_shaders", GravelessConfig.CLIENT.useShaders, x, rowY, rowW);
            rowY = clientRow("show_compass_display", GravelessConfig.CLIENT.showCompassDisplay, x, rowY, rowW);
            rowY = clientRow(
                    "show_grave_appearance_hint", GravelessConfig.CLIENT.showGraveAppearanceHint, x, rowY, rowW);
            clientRow("debug_logging", GravelessConfig.CLIENT.debugLogging, x, rowY, rowW);
        }
        ui.endScroll("list", sheetScroll, x + w - 3, listY, listH);
    }

    private void tab(
            String id, Component label, float x, float y, float w, boolean on, boolean enabled, Runnable action) {
        float state = ui.anim(id + "/on", on);
        ui.fill(x, y, w, 12, 6, Colors.multiplyAlpha(Theme.BUTTON_HOVER, state));
        int color = !enabled ? Theme.DISABLED : on || ui.hot(id) ? Theme.TEXT : Theme.DIM;
        ui.text(label, x + 8, y + 2, color);
        ui.region(
                id,
                x,
                y,
                w,
                12,
                enabled
                        ? clicked(() -> {
                            sheetScroll.reset();
                            action.run();
                        })
                        : null);
        if (!enabled && ui.hot(id)) {
            ui.tip(Component.translatable("graveless.menu.settings.operators"));
        }
    }

    private void heading(String key, float x, float y) {
        ui.text(Component.translatable(key), x + 1, y + 4, Theme.PRIMARY);
    }

    private Component name(String key) {
        return Component.translatable("graveless.configuration." + key);
    }

    private Component description(String key) {
        return Component.translatable("graveless.configuration." + key + ".tooltip");
    }

    private float rowHeight(String key, float w, float control) {
        return 11 * ui.lines(name(key), w - control) + 9 * ui.lines(description(key), w - control) + 7;
    }

    private float clientHeight(float w) {
        float total = rowHeight("grave_appearance", w, lookWidth() + 6);
        for (String key : List.of(
                "show_beam", "use_shaders", "show_compass_display", "show_grave_appearance_hint", "debug_logging")) {
            total += rowHeight(key, w, 28);
        }
        return total;
    }

    private float serverHeight(float w) {
        float total = 28;
        for (ServerSetting setting : ServerSetting.values()) {
            total += rowHeight(setting.key(), w, setting.isFlag() ? 28 : CONTROL_WIDTH + 6);
        }
        return total;
    }

    private float row(String key, float x, float y, float w, float control) {
        float height = rowHeight(key, w, control);
        float textY = y + 4;
        for (var line : font.split(name(key), (int) (w - control))) {
            ui.text(line, x + 1, textY, Theme.TEXT);
            textY += 11;
        }
        ui.paragraph(description(key), x + 1, textY, w - control, Theme.DIM);
        ui.fill(x, y + height - 1, w, 1, 0, 0x18FFFFFF);
        return height;
    }

    private static Component lookName() {
        return Component.translatable("graveless.appearance."
                + GravelessConfig.CLIENT.graveAppearance.get().id());
    }

    private float lookWidth() {
        return Math.min(82, ui.buttonWidth(lookName(), "eye"));
    }

    private float appearanceRow(float x, float y, float w) {
        float height = row("grave_appearance", x, y, w, lookWidth() + 6);
        float buttonW = lookWidth();
        ui.button(
                "look",
                x + w - buttonW,
                y + (height - 15) / 2,
                buttonW,
                lookName(),
                "eye",
                Variant.NORMAL,
                true,
                Component.translatable("graveless.menu.sheet.look"),
                clicked(() -> openSheet(Sheet.LOOK)));
        return y + height;
    }

    private float clientRow(String key, ModConfigSpec.BooleanValue value, float x, float y, float w) {
        float height = row(key, x, y, w, 28);
        ui.toggle("client/" + key, x + w - 22, y + (height - 11) / 2, value.get(), clicked(() -> {
            value.set(!value.get());
            value.save();
        }));
        return y + height;
    }

    private int settingValue(ServerSetting setting) {
        return pending.getOrDefault(setting, setting.get());
    }

    private float serverRow(ServerSetting setting, float x, float y, float w) {
        int value = settingValue(setting);
        String id = "server/" + setting.key();
        if (setting.isFlag()) {
            float height = row(setting.key(), x, y, w, 28);
            ui.toggle(id, x + w - 22, y + (height - 11) / 2, value != 0, clicked(() -> {
                pending.put(setting, value == 0 ? 1 : 0);
                sendSetting(setting);
            }));
            return y + height;
        }
        float height = row(setting.key(), x, y, w, CONTROL_WIDTH + 6);
        float boxX = x + w - CONTROL_WIDTH;
        float boxY = y + (height - 15) / 2;
        ui.fill(boxX, boxY, CONTROL_WIDTH, 14, Theme.CONTROL, Theme.INSET);
        ui.ring(boxX, boxY, CONTROL_WIDTH, 14, Theme.CONTROL, Theme.BORDER);
        step(id + "/less", setting, boxX, boxY, "minus", -1);
        step(id + "/more", setting, boxX + CONTROL_WIDTH - 14, boxY, "plus", 1);
        Component label = value < 0
                ? Component.translatable("graveless.menu.settings.unlimited")
                : Component.literal(Integer.toString(value));
        ui.textCentered(label, boxX + CONTROL_WIDTH / 2.0F, boxY + 3, CONTROL_WIDTH - 28, Theme.TEXT);
        return y + height;
    }

    private void step(String id, ServerSetting setting, float x, float y, String icon, int direction) {
        int value = settingValue(setting);
        boolean enabled = setting.clamp(value + direction) != value;
        float hover = ui.anim(id, enabled && ui.hot(id));
        ui.fill(x + 1, y + 1, 12, 12, 3, Colors.multiplyAlpha(Theme.BUTTON_HOVER, hover));
        ui.icon(icon, x + 3, y + 3, enabled ? Colors.lerp(hover, Theme.DIM, Theme.TEXT) : Theme.DISABLED);
        ui.region(
                id,
                x,
                y,
                14,
                14,
                () -> {
                    int amount = minecraft.hasControlDown() ? 100 : minecraft.hasShiftDown() ? 10 : 1;
                    stepping = setting;
                    pending.put(setting, setting.clamp(settingValue(setting) + direction * amount));
                },
                null,
                true);
        if (ui.hot(id)) {
            ui.tip(Component.translatable("graveless.menu.settings.step"));
        }
    }

    private void sendSetting(ServerSetting setting) {
        send(new GravelessNetworking.ServerSettingPayload(setting.ordinal(), settingValue(setting)));
    }

    private void drawLooks(float x, float y, float w, float h) {
        GraveAppearance current = GravelessConfig.CLIENT.graveAppearance.get();
        PlayerSkin skin = GhostSkins.get(ownerId, ownerName);
        float cellW = (w - 5) / 2;
        float cellH = Math.min((h - 5) / 2, 130);
        GraveAppearance[] looks = GraveAppearance.values();
        List<GraveDioramaRenderState.Preview> previews = new ArrayList<>();
        for (int i = 0; i < looks.length; i++) {
            GraveAppearance look = looks[i];
            String id = "look/" + look.id();
            boolean on = look == current;
            float chosen = ui.anim(id + "/on", on);
            float hover = ui.anim(id, ui.hot(id));
            float cellX = x + i % 2 * (cellW + 5);
            float cellY = y + i / 2 * (cellH + 5);
            ui.fill(
                    cellX,
                    cellY,
                    cellW,
                    cellH,
                    Theme.PANEL,
                    Colors.lerp(chosen, Colors.lerp(hover, Theme.INSET, Theme.BUTTON_HOVER), Theme.SELECTION));
            ui.ring(cellX, cellY, cellW, cellH, Theme.PANEL, Colors.lerp(chosen, Theme.BORDER, Theme.PRIMARY));
            Component label = Component.translatable("graveless.appearance." + look.id());
            float labelH = ui.lines(label, cellW - 6) * 10;
            centeredLines(label, cellX + 3, cellY + cellH - labelH - 2, cellW - 6, on ? Theme.PRIMARY : Theme.TEXT);
            if (slide.get() > 0.5F) {
                float room = cellH - labelH - 14;
                previews.add(new GraveDioramaRenderState.Preview(
                        look,
                        225.0F + 12 * hover,
                        cellX + cellW / 2,
                        cellY + cellH - labelH - 8,
                        room / (look == GraveAppearance.SPIRIT ? 2.1F : 1.6F)));
            }
            ui.region(id, cellX, cellY, cellW, cellH, clicked(() -> {
                GravelessConfig.CLIENT.graveAppearance.set(look);
                GravelessConfig.CLIENT.graveAppearance.save();
            }));
        }
        if (!previews.isEmpty()) {
            ScreenRectangle area =
                    new ScreenRectangle(Mth.floor(x), Mth.floor(y), Mth.ceil(w) + 1, Mth.ceil(cellH * 2 + 5) + 1);
            GraveDioramaRenderState.View view =
                    new GraveDioramaRenderState.View(new BlockState[0], modelFor(skin), skin, 0, 0, 0);
            ui.graphics()
                    .guiRenderState
                    .addPicturesInPictureState(new GraveDioramaRenderState.Previews(view, area, previews));
        }
    }

    private void drawNotices() {
        long now = Util.getMillis();
        notices.removeIf(active -> now > active.until() + Theme.SLIDE);
        float from = railShown() ? left + RAIL_WIDTH + 12 : left + 6;
        float to = sheetShown() ? sheetLeft() - 6 : right - 6;
        if (to - from < 120) {
            from = left + 6;
        }
        float room = Math.max(120, to - from);
        float y = top + 33;
        for (ActiveNotice active : notices) {
            if (now > active.until()) {
                active.shown().animateTo(0, Theme.SLIDE);
            }
            float shown = active.shown().get();
            int w = active.notice().width((int) Math.min(210, room));
            float x = Mth.clamp(from + (room - w) / 2, left + 6, Math.max(left + 6, right - 6 - w));
            ui.graphics().nextStratum();
            ui.alpha(shown);
            active.notice().draw(ui, x, y - 5 * (1 - shown), w);
            ui.alpha(1);
            y += (active.notice().height(w) + 4) * shown;
        }
    }

    private boolean canTake(GraveSummary summary) {
        if (admin) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null
                || mc.level == null
                || !mc.level.dimension().equals(summary.pos().dimension())) {
            return false;
        }
        GhostClientManager.ClientGhost ghost = GhostClientManager.get(summary.recordId());
        BlockPos pos = ghost == null ? summary.pos().pos() : ghost.pos();
        int range = GravelessConfig.SERVER.claimRange.get() + 2;
        return mc.player.position().distanceToSqr(Vec3.atCenterOf(pos)) <= (double) range * range;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        setFocused(null);
        return ui.press(event.x(), event.y());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return ui.drag(event.x(), event.y(), dx, dy) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        ui.release();
        if (stepping != null) {
            ServerSetting setting = stepping;
            stepping = null;
            sendSetting(setting);
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (ui.wheel(mouseX, mouseY, scrollY)) {
            return true;
        }
        float factor = scrollY > 0 ? 1.15F : 1.0F / 1.15F;
        dioramaZoom = Mth.clamp(dioramaZoom * factor, 0.5F, 3.5F);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE && (confirmDelete || sheet != Sheet.ITEMS)) {
            if (confirmDelete) {
                confirmDelete = false;
            } else {
                openSheet(Sheet.ITEMS);
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
