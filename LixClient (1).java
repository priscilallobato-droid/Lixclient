package lix;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Mod(modid = "lixclient", name = "Lix Client", version = "0.1", clientSideOnly = true)
public class LixClient {
    static final String[] NAMES = {"FPS", "CPS", "Keystrokes", "Coordenadas", "Ping",
            "Armadura", "Pocoes", "Toggle Sprint", "Fullbright", "Zoom (C)"};
    static final boolean[] ON = new boolean[NAMES.length];
    static Configuration config;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final KeyBinding menuKey = new KeyBinding("Menu do Lix", Keyboard.KEY_RSHIFT, "Lix Client");
    private final KeyBinding zoomKey = new KeyBinding("Zoom", Keyboard.KEY_C, "Lix Client");
    private final List<Long> left = new ArrayList<Long>();
    private final List<Long> right = new ArrayList<Long>();
    private float oldFov, oldGamma;
    private boolean zooming, bright, sprinting;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        config = new Configuration(e.getSuggestedConfigurationFile());
        config.load();
        for (int i = 0; i < NAMES.length; i++)
            ON[i] = config.get("mods", NAMES[i], true).getBoolean();
        config.save();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        ClientRegistry.registerKeyBinding(menuKey);
        ClientRegistry.registerKeyBinding(zoomKey);
        MinecraftForge.EVENT_BUS.register(this);
    }

    static void toggle(int i) {
        ON[i] = !ON[i];
        config.get("mods", NAMES[i], true).set(ON[i]);
        config.save();
    }

    @SubscribeEvent
    public void onMouse(MouseEvent e) {
        if (!e.buttonstate) return;
        if (e.button == 0) left.add(System.currentTimeMillis());
        if (e.button == 1) right.add(System.currentTimeMillis());
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START || mc.thePlayer == null) return;
        if (menuKey.isPressed()) mc.displayGuiScreen(new Menu());

        int sprint = mc.gameSettings.keyBindSprint.getKeyCode();
        if (ON[7] && mc.currentScreen == null) {
            KeyBinding.setKeyBindState(sprint, true);
            sprinting = true;
        } else if (sprinting && !ON[7]) {
            KeyBinding.setKeyBindState(sprint, false);
            sprinting = false;
        }

        if (ON[8]) {
            if (!bright) { oldGamma = mc.gameSettings.gammaSetting; bright = true; }
            mc.gameSettings.gammaSetting = 100F;
        } else if (bright) {
            mc.gameSettings.gammaSetting = oldGamma;
            bright = false;
        }

        boolean zoom = ON[9] && mc.currentScreen == null && zoomKey.isKeyDown();
        if (zoom && !zooming) {
            oldFov = mc.gameSettings.fovSetting;
            mc.gameSettings.fovSetting = oldFov / 4F;
            zooming = true;
        } else if (!zoom && zooming) {
            mc.gameSettings.fovSetting = oldFov;
            zooming = false;
        }
    }

    private int cps(List<Long> clicks) {
        long limit = System.currentTimeMillis() - 1000;
        while (!clicks.isEmpty() && clicks.get(0) < limit) clicks.remove(0);
        return clicks.size();
    }

    private int line(String text, int y) {
        mc.fontRendererObj.drawStringWithShadow(text, 4, y, 0xFFFFFF);
        return y + 11;
    }

    private void key(KeyBinding k, String label, int x, int y, int w) {
        boolean down = k.isKeyDown();
        Gui.drawRect(x, y, x + w, y + 20, down ? 0xCCFFFFFF : 0x88000000);
        mc.fontRendererObj.drawString(label,
                x + (w - mc.fontRendererObj.getStringWidth(label)) / 2, y + 6,
                down ? 0x000000 : 0xFFFFFF);
    }

    @SubscribeEvent
    public void onRender(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.ALL || mc.gameSettings.showDebugInfo) return;
        int y = line("\u00a7bLix Client", 4);
        if (ON[0]) y = line("FPS: " + Minecraft.getDebugFPS(), y);
        if (ON[1]) y = line("CPS: " + cps(left) + " | " + cps(right), y);
        if (ON[3]) y = line(String.format("XYZ: %.0f %.0f %.0f %s", mc.thePlayer.posX,
                mc.thePlayer.posY, mc.thePlayer.posZ, mc.thePlayer.getHorizontalFacing().getName()), y);
        if (ON[4]) {
            NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
            if (info != null) y = line("Ping: " + info.getResponseTime() + " ms", y);
        }
        if (ON[6]) {
            for (PotionEffect p : mc.thePlayer.getActivePotionEffects()) {
                String name = I18n.format(Potion.potionTypes[p.getPotionID()].getName());
                y = line(name + " " + (p.getAmplifier() + 1) + " - " + Potion.getDurationString(p), y);
            }
        }
        if (ON[2]) {
            y += 4;
            key(mc.gameSettings.keyBindForward, "W", 26, y, 20);
            key(mc.gameSettings.keyBindLeft, "A", 4, y + 22, 20);
            key(mc.gameSettings.keyBindBack, "S", 26, y + 22, 20);
            key(mc.gameSettings.keyBindRight, "D", 48, y + 22, 20);
            key(mc.gameSettings.keyBindAttack, "LMB", 4, y + 44, 31);
            key(mc.gameSettings.keyBindUseItem, "RMB", 37, y + 44, 31);
            key(mc.gameSettings.keyBindJump, "---", 4, y + 66, 64);
        }
        if (ON[5]) {
            ScaledResolution res = new ScaledResolution(mc);
            int x = res.getScaledWidth() - 20;
            int ay = res.getScaledHeight() / 2 - 36;
            GlStateManager.color(1F, 1F, 1F, 1F);
            RenderHelper.enableGUIStandardItemLighting();
            for (int i = 3; i >= 0; i--) {
                ItemStack item = mc.thePlayer.inventory.armorInventory[i];
                if (item == null) continue;
                mc.getRenderItem().renderItemAndEffectIntoGUI(item, x, ay);
                mc.getRenderItem().renderItemOverlays(mc.fontRendererObj, item, x, ay);
                ay += 18;
            }
            RenderHelper.disableStandardItemLighting();
        }
    }

    static class Menu extends GuiScreen {
        @Override
        public void initGui() {
            buttonList.clear();
            for (int i = 0; i < NAMES.length; i++)
                buttonList.add(new GuiButton(i, width / 2 - 155 + (i % 2) * 160,
                        50 + (i / 2) * 24, 150, 20, label(i)));
        }

        private String label(int i) {
            return NAMES[i] + ": " + (ON[i] ? "\u00a7aON" : "\u00a7cOFF");
        }

        @Override
        protected void actionPerformed(GuiButton b) throws IOException {
            toggle(b.id);
            b.displayString = label(b.id);
        }

        @Override
        public void drawScreen(int mx, int my, float t) {
            drawDefaultBackground();
            drawCenteredString(fontRendererObj, "Lix Client", width / 2, 25, 0x55FFFF);
            super.drawScreen(mx, my, t);
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }
}
