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
    private int examplesScroll;
    private String status = "Saved automatically";

    public FlowSettingsScreen(Screen parent) {
        super(Component.literal("Inventory Flow"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        MovementController.releaseAll();
        panelWidth = Math.min(420, width - 20);
        left = (width - panelWidth) / 2;
        int tabWidth = (panelWidth - 8) / 3;
        int x = left;
        for (Page option : Page.values()) {
            Button tab = button(label(option), x, 30, tabWidth, () -> {
                page = option;
                examplesScroll = 0;
                rebuildWidgets();
            }, "Show " + label(option).toLowerCase());
            tab.active = page != option;
            x += tabWidth + 4;
        }

        if (page == Page.CONTROLS) addControls();
        if (page == Page.SCREENS) addScreens();

        int footerY = height - 27;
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
        button(toggle("Drag", c.dragEnabled), left, 59, half, () -> { c.dragEnabled = !c.dragEnabled; changed(); },
                "Hold left click to gather matching stacks; hold right click to place one per ordinary slot");
        button(toggle("Wheel", c.scrollEnabled), right, 59, half, () -> { c.scrollEnabled = !c.scrollEnabled; changed(); },
                "Hover an ordinary slot: wheel down sends items, wheel up retrieves matching items");
        button(toggle("Sort", c.sortEnabled), left, 82, half, () -> { c.sortEnabled = !c.sortEnabled; changed(); },
                "Sort only the supported region under the pointer; armor, outputs and custom slots are excluded");
        button(toggle("Movement", c.movementEnabled), right, 82, half, () -> { c.movementEnabled = !c.movementEnabled; changed(); },
                "Optional movement in audited vanilla screens; stops for typing, focus loss and screen changes");
        button(c.reverseScroll ? "Wheel: reversed" : "Wheel: pack direction", left, 105, half, () -> {
            c.reverseScroll = !c.reverseScroll; changed();
        }, "Pack direction: down sends away from the hovered slot; up retrieves into it");
        button("Click spacing: " + c.intervalTicks + " ticks", right, 105, half, () -> {
            c.intervalTicks = c.intervalTicks >= 10 ? 3 : c.intervalTicks + 1; changed();
        }, "Minimum spacing between server-validated clicks; one tick is 1/20 second");
        button("Wait limit: " + c.timeoutTicks / 20 + " sec", left, 128, half, () -> {
            c.timeoutTicks = c.timeoutTicks >= 400 ? 100 : c.timeoutTicks + 100; changed();
        }, "Stop a pending action if the server does not confirm it before this limit");
        button("Remap keys...", right, 128, half, () -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options)),
                "Find the Inventory Flow category in Minecraft Controls to remap Sort and Settings");
    }

    private void addScreens() {
        FlowConfig c = FlowConfig.get();
        int controlWidth = 65;
        int labelWidth = panelWidth - controlWidth * 2 - 8;
        int y = 60;
        for (Map.Entry<String, String> entry : FlowConfig.SUPPORTED_SCREENS.entrySet()) {
            String key = entry.getKey();
            button(c.disabledScreens.contains(key) ? "Items: off" : "Items: on", left + labelWidth + 4, y,
                    controlWidth, () -> {
                        if (!c.disabledScreens.remove(key)) c.disabledScreens.add(key);
                        changed();
                    }, "Disable item controls for " + entry.getValue().toLowerCase());
            button(c.movementScreens.contains(key) ? "Move: allow" : "Move: off", left + labelWidth + 8 + controlWidth, y,
                    controlWidth, () -> {
                        if (!c.movementScreens.remove(key)) c.movementScreens.add(key);
                        changed();
                    }, "Allow movement here when the global Movement switch is on; typing still blocks it");
            y += 25;
        }
    }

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
        // Screen.render invokes this before widgets. This opaque page needs no background blur.
        g.fill(0, 0, width, height, 0xFF111525);
        g.fill(left - 5, 25, left + panelWidth + 5, height - 33, 0xFF1C2238);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 10, 0xFFE6DCFF);
        if (page == Page.CONTROLS) {
            drawLine(g, "Sort key: " + FlowKeys.SORT.getTranslatedKeyMessage().getString(), 155, 0xFFE8E8F3);
            drawLine(g, "Empty the cursor before sorting.", 168, 0xFFB7C2DE);
            drawLine(g, "Movement uses your Minecraft keyboard binds.", 181, 0xFFB7C2DE);
        } else if (page == Page.SCREENS) {
            int y = 66;
            int labelWidth = panelWidth - 138;
            for (String label : FlowConfig.SUPPORTED_SCREENS.values()) {
                g.drawString(font, font.plainSubstrByWidth(label, labelWidth), left, y, 0xFFE8E8F3, false);
                y += 25;
            }
            drawLine(g, "Unknown / custom screens: disabled", 166, 0xFFE6CA9F);
            drawLine(g, "Move: allow still needs global Movement on.", 179, 0xFFB7C2DE);
        } else {
            renderExamples(g);
        }
        g.drawCenteredString(font, font.plainSubstrByWidth(status, panelWidth), width / 2, height - 40, 0xFFABB9D5);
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
                "If an overlay's search focus cannot be checked, movement stays suspended. Anya Storage and Accessories keep their own controls.",
                "Only ordinary inventory clicks are sent. A changed menu, unexpected server state or timeout stops the action."
        )) {
            lines.addAll(font.split(Component.literal(paragraph), panelWidth - 12));
            lines.add(FormattedCharSequence.EMPTY);
        }
        int visibleLines = Math.max(1, (height - 108) / 11);
        examplesScroll = Math.min(examplesScroll, Math.max(0, lines.size() - visibleLines));
        g.enableScissor(left, 58, left + panelWidth, height - 48);
        for (int i = 0; i < visibleLines && i + examplesScroll < lines.size(); i++) {
            g.drawString(font, lines.get(i + examplesScroll), left + 3, 59 + i * 11, 0xFFD3DBF0, false);
        }
        g.disableScissor();
        if (lines.size() > visibleLines) {
            g.drawString(font, "Scroll for more", left, height - 52, 0xFF9CACCC, false);
        }
    }

    private void drawLine(GuiGraphics g, String text, int y, int color) {
        if (y + 10 < height - 43) g.drawString(font, font.plainSubstrByWidth(text, panelWidth), left, y, color, false);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (page == Page.EXAMPLES && vertical != 0) {
            examplesScroll = Math.max(0, examplesScroll + (vertical > 0 ? -3 : 3));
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
