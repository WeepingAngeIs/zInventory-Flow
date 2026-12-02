package dev.anya.inventoryflow.client;

import dev.anya.inventoryflow.config.FlowConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Small, keyboard-navigable settings with separate control, screen, and example pages. */
public final class FlowSettingsScreen extends Screen {
    private enum Page { CONTROLS, SCREENS, EXAMPLES }
    private final Screen parent;
    private Page page = Page.CONTROLS;
    private int left;
    private int panelWidth;
    private int top;
    private int panelHeight;
    private int examplesScroll;
    private int screensScroll;
    private String status = "Saved automatically";

    public FlowSettingsScreen(Screen parent) {
        super(Component.literal("Inventory Flow"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        MovementController.releaseAll();
        panelWidth = Math.min(400, width - 48);
        panelHeight = Math.min(254, height - 32);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int tabWidth = (panelWidth - 8) / 3;
        int x = left;
        for (Page option : Page.values()) {
            Button tab = button(label(option), x, top + 27, tabWidth, () -> {
                page = option;
                examplesScroll = 0;
                rebuildWidgets();
            }, "Show " + label(option).toLowerCase());
            tab.active = page != option;
            x += tabWidth + 4;
        }

        if (page == Page.CONTROLS) addControls();
        if (page == Page.SCREENS) addScreens();

        int footerY = top + panelHeight - 27;
        int third = (panelWidth - 8) / 3;
        button("Disable all", left, footerY, third, () -> {
            FlowConfig.disableAll();
            changed();
        }, "Turn every Inventory Flow feature off immediately");
        button("Reset defaults", left + third + 4, footerY, third, () -> {
            FlowConfig.resetDefaults();
            changed();
        }, "Restore safe defaults; movement stays off and unknown screens stay disabled");
        button("Done", left + (third + 4) * 2, footerY, third, this::onClose, "Return to the previous screen");
    }

    private void addControls() {
        FlowConfig c = FlowConfig.get();
        int half = (panelWidth - 4) / 2;
        int right = left + half + 4;
        button(toggle("Drag", c.dragEnabled), left, top + 56, half, () -> { c.dragEnabled = !c.dragEnabled; changed(); },
                "Hold left click to gather matching stacks; hold right click to place one per ordinary slot");
        button(toggle("Wheel", c.scrollEnabled), right, top + 56, half, () -> { c.scrollEnabled = !c.scrollEnabled; changed(); },
                "Hover an ordinary slot: wheel down sends items, wheel up retrieves matching items");
        button(toggle("Sort", c.sortEnabled), left, top + 79, half, () -> { c.sortEnabled = !c.sortEnabled; changed(); },
                "Sort only the supported region under the pointer; armor, outputs and custom slots are excluded");
        button(toggle("Movement", c.movementEnabled), right, top + 79, half, () -> { c.movementEnabled = !c.movementEnabled; changed(); },
                "Optional movement in audited screens and native versions; stops for typing, focus loss and screen changes");
        button(c.reverseScroll ? "Wheel: reversed" : "Wheel: pack direction", left, top + 102, half, () -> {
            c.reverseScroll = !c.reverseScroll; changed();
        }, "Pack direction: down sends away from the hovered slot; up retrieves into it");
        button("Click spacing: " + c.intervalTicks + " ticks", right, top + 102, half, () -> {
            c.intervalTicks = c.intervalTicks >= 10 ? 3 : c.intervalTicks + 1; changed();
        }, "Minimum spacing between server-validated clicks; one tick is 1/20 second");
        button("Wait limit: " + c.timeoutTicks / 20 + " sec", left, top + 125, half, () -> {
            c.timeoutTicks = c.timeoutTicks >= 400 ? 100 : c.timeoutTicks + 100; changed();
        }, "Stop a pending action if the server does not confirm it before this limit");
        button("Remap keys...", right, top + 125, half, () -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options)),
                "Find the Inventory Flow category in Minecraft Controls to remap Sort and Settings");
    }

    private void addScreens() {
        FlowConfig c = FlowConfig.get();
        int controlWidth = 65;
        int labelWidth = panelWidth - controlWidth * 2 - 8;
        int y = top + 56;
        List<Map.Entry<String, String>> entries = new ArrayList<>(FlowConfig.SUPPORTED_SCREENS.entrySet());
        int visible = visibleScreens();
        screensScroll = Math.min(screensScroll, Math.max(0, entries.size() - visible));
        for (Map.Entry<String, String> entry : entries.subList(screensScroll, Math.min(entries.size(), screensScroll + visible))) {
            String key = entry.getKey();
            boolean nativeItems = key.equals(FlowConfig.STORAGE);
            String kind = FlowConfig.accessoriesScreen(key) ? "Drag" : "Items";
            Button items = button(nativeItems ? "Native" : toggle(kind, !c.disabledScreens.contains(key)), left + labelWidth + 4, y,
                    controlWidth, () -> {
                        if (!c.disabledScreens.remove(key)) c.disabledScreens.add(key);
                        changed();
                    }, nativeItems ? "Storage owns all item controls; Flow never automates its proxy slots"
                            : FlowConfig.accessoriesScreen(key) ? "Drag in the 27 main player slots only; wheel, sort, hotbar and equipment remain native"
                            : "Disable item controls for " + entry.getValue().toLowerCase());
            items.active = !nativeItems;
            button(c.movementScreens.contains(key) ? "Move: allow" : "Move: off", left + labelWidth + 8 + controlWidth, y,
                    controlWidth, () -> {
                        if (!c.movementScreens.remove(key)) c.movementScreens.add(key);
                        changed();
                    }, "Needs global Movement on and the audited version/view; focused native controls still block it");
            y += 25;
        }
        if (entries.size() > visible) {
            button("Previous", left, top + panelHeight - 79, 74, () -> { screensScroll = Math.max(0, screensScroll - visible); rebuildWidgets(); },
                    "Previous supported screens").active = screensScroll > 0;
            button("Next", left + panelWidth - 74, top + panelHeight - 79, 74,
                    () -> { screensScroll = Math.min(entries.size() - visible, screensScroll + visible); rebuildWidgets(); },
                    "More supported screens").active = screensScroll + visible < entries.size();
        }
    }

    private int visibleScreens() { return Math.max(1, (panelHeight - 147) / 25); }

    private Button button(String label, int x, int y, int w, Runnable action, String tooltip) {
        Button button = Button.builder(Component.literal(label), ignored -> action.run()).bounds(x, y, w, 20).build();
        button.setTooltip(Tooltip.create(Component.literal(tooltip)));
        return addRenderableWidget(button);
    }

    private void changed() {
        MovementController.releaseAll();
        status = FlowConfig.save() ? "Saved automatically" : "Could not save; active for this session";
        rebuildWidgets();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Draw only local backing in-game. Do not invoke the full-screen
        // blur/dim pass: the live world remains visible around and through us.
        if (minecraft == null || minecraft.level == null) g.fill(0, 0, width, height, 0xFF111525);
        int right = left + panelWidth + 8;
        int bottom = top + panelHeight;
        g.fill(left - 8, top, right, bottom, 0xB8111525);
        g.fill(left - 8, top, right, top + 1, 0x809B8AB5);
        g.fill(left - 8, bottom - 1, right, bottom, 0x809B8AB5);
        g.fill(left - 8, top, left - 7, bottom, 0x809B8AB5);
        g.fill(right - 1, top, right, bottom, 0x809B8AB5);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, top + 10, 0xFFE6DCFF);
        if (page == Page.CONTROLS) {
            drawLine(g, "Sort key: " + FlowKeys.SORT.getTranslatedKeyMessage().getString(), top + 150, 0xFFE8E8F3);
            drawLine(g, "Empty the cursor before sorting.", top + 163, 0xFFB7C2DE);
            drawLine(g, "Movement uses your Minecraft keyboard binds.", top + 176, 0xFFB7C2DE);
        } else if (page == Page.SCREENS) {
            int y = top + 62;
            int labelWidth = panelWidth - 138;
            List<String> labels = new ArrayList<>(FlowConfig.SUPPORTED_SCREENS.values());
            for (String label : labels.subList(screensScroll, Math.min(labels.size(), screensScroll + visibleScreens()))) {
                List<FormattedCharSequence> labelLines = font.split(Component.literal(label), labelWidth);
                int labelY = y - (labelLines.size() > 1 ? 5 : 0);
                for (int i = 0; i < Math.min(2, labelLines.size()); i++)
                    g.drawString(font, labelLines.get(i), left, labelY + i * 10, 0xFFE8E8F3, false);
                y += 25;
            }
            drawLine(g, "Unknown screens / native versions: disabled", top + panelHeight - 53, 0xFFE6CA9F);
        } else {
            renderExamples(g);
        }
        g.drawCenteredString(font, font.plainSubstrByWidth(status, panelWidth), width / 2, top + panelHeight - 40, 0xFFABB9D5);
    }

    private void renderExamples(GuiGraphics g) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (String paragraph : List.of(
                "Hold + drag: gather matching items with left click, or place one per ordinary slot with right click.",
                "Wheel down sends items out of the hovered region; wheel up pulls matching items back. Reverse it on Controls.",
                "Middle click sorts only the supported region under your pointer. Place the held cursor stack first.",
                "Close the vanilla recipe book for Flow controls. Its separate search field suspends item actions and movement while the book is open.",
                "Movement starts off. It uses Minecraft's keyboard bindings. Sneak held before opening stays held; flying uses the current sneak key.",
                "Typing, unknown screens, riding, screen changes and focus loss suppress movement. Mouse/scancode movement binds are ignored.",
                "Accessories: drag only in the 27 main player slots, in the audited experimental or original screen. Hotbar, crafting, equipment, shift-transfer, wheel and sort stay native.",
                "Anya Storage: all item controls stay native. Optional movement is limited to a physically opened cube; search, settings drawers, remote and tablet views block it.",
                "Native screens require the audited mod versions. Arrow, Tab and Enter movement remaps stay reserved for their navigation.",
                "If an overlay's search focus cannot be checked, movement stays suspended. No native text field or popup is clicked through.",
                "Only ordinary inventory clicks are sent. A changed menu, unexpected server state or timeout stops the action."
        )) {
            lines.addAll(font.split(Component.literal(paragraph), panelWidth - 12));
            lines.add(FormattedCharSequence.EMPTY);
        }
        int contentTop = top + 56;
        int contentBottom = top + panelHeight - 60;
        int visibleLines = Math.max(1, (contentBottom - contentTop) / 11);
        examplesScroll = Math.min(examplesScroll, Math.max(0, lines.size() - visibleLines));
        g.enableScissor(left, contentTop, left + panelWidth, contentBottom);
        for (int i = 0; i < visibleLines && i + examplesScroll < lines.size(); i++) {
            g.drawString(font, lines.get(i + examplesScroll), left + 3, contentTop + i * 11, 0xFFD3DBF0, false);
        }
        g.disableScissor();
        if (lines.size() > visibleLines) {
            g.drawString(font, "Scroll for more", left, top + panelHeight - 53, 0xFF9CACCC, false);
        }
    }

    private void drawLine(GuiGraphics g, String text, int y, int color) {
        if (y + 10 <= top + panelHeight - 42) g.drawString(font, font.plainSubstrByWidth(text, panelWidth), left, y, color, false);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (page == Page.EXAMPLES && vertical != 0) {
            examplesScroll = Math.max(0, examplesScroll + (vertical > 0 ? -3 : 3));
            return true;
        }
        if (page == Page.SCREENS && vertical != 0) {
            screensScroll = Math.max(0, Math.min(FlowConfig.SUPPORTED_SCREENS.size() - visibleScreens(),
                    screensScroll + (vertical > 0 ? -1 : 1)));
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void onClose() {
        MovementController.releaseAll();
        FlowConfig.save();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String toggle(String label, boolean value) {
        return label + (value ? ": on" : ": off");
    }

    private static String label(Page page) {
        return switch (page) {
            case CONTROLS -> "Controls";
            case SCREENS -> "Screens";
            case EXAMPLES -> "Examples";
        };
    }
}
