package redhatcraft;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.client.config.GuiSlider;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;

public class Extras {
    static int volume = 100;
    private GuiSlider slider;
    private List menuButtons;
    private int background, logo;
    private float backgroundRatio, logoRatio;
    private boolean menuBroken;

    private File volumeFile() { return new File(Loader.instance().getConfigDir(), "redhatcraft-volume.txt"); }

    void setup() {
        try {
            BufferedReader r = new BufferedReader(new FileReader(volumeFile()));
            try { volume = Math.max(0, Math.min(100, Integer.parseInt(r.readLine().trim()))); } finally { r.close(); }
        } catch (Exception ignored) { }
        try {
            File target = new File(Loader.instance().getConfigDir().getAbsoluteFile().getParentFile(),
                    "resources/assets/minecraft/textures/gui/title/mojang.png");
            target.getParentFile().mkdirs();
            ImageIO.write(image("splash"), "png", target);
        } catch (Exception e) { e.printStackTrace(); }
    }

    private static BufferedImage image(String name) throws IOException {
        InputStream in = Extras.class.getResourceAsStream("/redhatcraft/" + name + ".png");
        try { return ImageIO.read(in); } finally { in.close(); }
    }

    @SuppressWarnings("unchecked")
    @SubscribeEvent
    public void init(GuiScreenEvent.InitGuiEvent.Post e) {
        if (e.gui instanceof GuiMainMenu) menuButtons = e.buttonList;
        if (e.gui instanceof GuiScreenOptionsSounds) {
            slider = new GuiSlider(9177, e.gui.field_146294_l / 2 - 155, e.gui.field_146295_m / 6 + 108, 310, 20,
                    "Mod Volume: ", "%", 0, 100, volume, false, true);
            e.buttonList.add(slider);
        }
    }

    void tick() {
        if (slider == null || slider.getValueInt() == volume) return;
        volume = slider.getValueInt();
        try {
            FileWriter w = new FileWriter(volumeFile());
            try { w.write(Integer.toString(volume)); } finally { w.close(); }
        } catch (IOException e) { e.printStackTrace(); }
    }

    @SubscribeEvent
    public void menu(GuiScreenEvent.DrawScreenEvent.Pre e) {
        if (menuBroken || menuButtons == null || !(e.gui instanceof GuiMainMenu)) return;
        try {
            if (background == 0) {
                BufferedImage b = image("background"), l = image("logo");
                backgroundRatio = b.getWidth() / (float) b.getHeight();
                logoRatio = l.getWidth() / (float) l.getHeight();
                background = texture(b);
                logo = texture(l);
            }
            float w = e.gui.field_146294_l, h = e.gui.field_146295_m;
            float bw = Math.max(w, h * backgroundRatio), bh = bw / backgroundRatio;
            quad(background, (w - bw) / 2, (h - bh) / 2, bw, bh);
            float lh = Math.min(50, h / 4 - 4), lw = lh * logoRatio;
            quad(logo, (w - lw) / 2, Math.max(2, h / 4 + 44 - lh), lw, lh);
            for (Object button : menuButtons)
                ((GuiButton) button).func_146112_a(Minecraft.func_71410_x(), e.mouseX, e.mouseY);
            e.setCanceled(true);
        } catch (Throwable t) {
            menuBroken = true;
            t.printStackTrace();
        }
    }

    private static int texture(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
        ByteBuffer px = BufferUtils.createByteBuffer(argb.length * 4);
        for (int c : argb) px.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >>> 24));
        px.flip();
        int old = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_PIXEL_STORE_BIT);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        int id = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px);
        GL11.glPopClientAttrib();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, old);
        return id;
    }

    private static void quad(int texture, float x, float y, float w, float h) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0, 1); GL11.glVertex2f(x, y + h);
        GL11.glTexCoord2f(1, 1); GL11.glVertex2f(x + w, y + h);
        GL11.glTexCoord2f(1, 0); GL11.glVertex2f(x + w, y);
        GL11.glEnd();
        GL11.glPopAttrib();
    }
}
