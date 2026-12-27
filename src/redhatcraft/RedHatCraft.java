package redhatcraft;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.openal.*;
import org.lwjgl.opengl.*;

@Mod(modid = "redhatcraft", name = "RedHatCraft", version = "1.3", acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.8]")
public class RedHatCraft {
    static final int FPS = 15, VIDEOS = 4;
    static final float[][] ZONES = {
        {0, 0.000f, 0.015f, 0.265f, 0.305f},
        {1, 0.270f, 0.008f, 0.420f, 0.195f},
        {2, 0.715f, 0.020f, 0.280f, 0.150f},
        {3, 0.003f, 0.465f, 0.180f, 0.525f},
        {0, 0.690f, 0.740f, 0.305f, 0.250f},
    };
    private final ExecutorService loader = Executors.newFixedThreadPool(2, new ThreadFactory() {
        public Thread newThread(Runnable r) { Thread t = new Thread(r, "redhatcraft-loader"); t.setDaemon(true); return t; }
    });
    private final int[] texture = new int[VIDEOS], source = new int[VIDEOS], buffer = new int[VIDEOS];
    private final int[] shown = {-1, -1, -1, -1}, pendingFrame = new int[VIDEOS];
    private final List<Future<BufferedImage>> pending = new ArrayList<Future<BufferedImage>>(Collections.<Future<BufferedImage>>nCopies(VIDEOS, null));
    private boolean visible = true, sound = true, f6, f7, broken;

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        FMLCommonHandler.instance().bus().register(this);
        extras.setup();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(extras);
    }

    private final Extras extras = new Extras();

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END || broken) return;
        try {
            extras.tick();
            boolean a = Keyboard.isKeyDown(Keyboard.KEY_F6), b = Keyboard.isKeyDown(Keyboard.KEY_F7);
            if (a && !f6) { visible = !visible; if (!visible) stopSounds(); }
            if (b && !f7) sound = !sound;
            f6 = a; f7 = b;
            if (!visible) return;
            for (int v = 0; v < VIDEOS; v++) {
                if (source[v] == 0 || !AL10.alIsSource(source[v])) play(v);
                AL10.alSourcef(source[v], AL10.AL_GAIN, sound ? 0.4f * Extras.volume / 100f : 0f);
                float seconds = AL10.alGetSourcef(source[v], AL11.AL_SEC_OFFSET);
                AL10.alGetError();
                update(v, (int) (seconds * FPS));
            }
            draw();
        } catch (Throwable t) {
            broken = true;
            t.printStackTrace();
        }
    }

    private void stopSounds() {
        for (int v = 0; v < VIDEOS; v++) {
            if (source[v] != 0 && AL10.alIsSource(source[v])) {
                AL10.alSourceStop(source[v]);
                AL10.alDeleteSources(source[v]);
                AL10.alDeleteBuffers(buffer[v]);
            }
            source[v] = 0;
        }
        AL10.alGetError();
    }

    private byte[] read(String path) throws IOException {
        InputStream in = RedHatCraft.class.getResourceAsStream(path);
        if (in == null) return null;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] chunk = new byte[65536];
            for (int n; (n = in.read(chunk)) > 0; ) out.write(chunk, 0, n);
            return out.toByteArray();
        } finally { in.close(); }
    }

    private void play(int v) throws IOException {
        byte[] pcm = read("/redhatcraft/" + v + "/audio.pcm");
        ByteBuffer data = BufferUtils.createByteBuffer(pcm.length);
        data.put(pcm).flip();
        AL10.alGetError();
        buffer[v] = AL10.alGenBuffers();
        AL10.alBufferData(buffer[v], AL10.AL_FORMAT_STEREO16, data, 32000);
        source[v] = AL10.alGenSources();
        AL10.alSourcei(source[v], AL10.AL_BUFFER, buffer[v]);
        AL10.alSourcei(source[v], AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AL10.alSourcei(source[v], AL10.AL_LOOPING, AL10.AL_TRUE);
        AL10.alSourcePlay(source[v]);
        int error = AL10.alGetError();
        if (error != AL10.AL_NO_ERROR) throw new IOException("OpenAL error " + error);
    }

    private Future<BufferedImage> load(final int v, final int frame) {
        return loader.submit(new Callable<BufferedImage>() {
            public BufferedImage call() throws IOException {
                byte[] jpg = read("/redhatcraft/" + v + "/" + (frame + 1) + ".jpg");
                return jpg == null ? null : ImageIO.read(new ByteArrayInputStream(jpg));
            }
        });
    }

    private void update(int v, int frame) throws Exception {
        Future<BufferedImage> f = pending.get(v);
        if (f != null && f.isDone()) {
            BufferedImage img = f.get();
            pending.set(v, null);
            if (img != null) { upload(v, img); shown[v] = pendingFrame[v]; }
        }
        if (pending.get(v) == null && frame != shown[v]) { pendingFrame[v] = frame; pending.set(v, load(v, frame)); }
    }

    private void upload(int v, BufferedImage img) {
        int texW = img.getWidth(), texH = img.getHeight();
        int[] argb = img.getRGB(0, 0, texW, texH, null, 0, texW);
        ByteBuffer px = BufferUtils.createByteBuffer(argb.length * 4);
        for (int c : argb) px.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) 255);
        px.flip();
        int old = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_PIXEL_STORE_BIT);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        if (texture[v] == 0) texture[v] = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture[v]);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, texW, texH, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px);
        GL11.glPopClientAttrib();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, old);
    }

    private void draw() {
                int sw = Display.getWidth(), sh = Display.getHeight();
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL20.glUseProgram(0);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glViewport(0, 0, sw, sh);
        GL11.glMatrixMode(GL11.GL_PROJECTION); GL11.glPushMatrix(); GL11.glLoadIdentity();
        GL11.glOrtho(0, sw, sh, 0, -1, 1);
        GL11.glMatrixMode(GL11.GL_MODELVIEW); GL11.glPushMatrix(); GL11.glLoadIdentity();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glColorMask(true, true, true, true);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_REPLACE);
        for (float[] z : ZONES) {
            int v = (int) z[0];
            if (texture[v] == 0) continue;
            float x = z[1] * sw, y = z[2] * sh, w = z[3] * sw, h = z[4] * sh;
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture[v]);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0, 0); GL11.glVertex2f(x, y);
            GL11.glTexCoord2f(0, 1); GL11.glVertex2f(x, y + h);
            GL11.glTexCoord2f(1, 1); GL11.glVertex2f(x + w, y + h);
            GL11.glTexCoord2f(1, 0); GL11.glVertex2f(x + w, y);
            GL11.glEnd();
        }
        GL11.glMatrixMode(GL11.GL_PROJECTION); GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW); GL11.glPopMatrix();
        GL11.glPopAttrib();
        GL20.glUseProgram(program);
    }
}
