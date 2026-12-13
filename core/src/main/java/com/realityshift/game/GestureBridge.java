package com.realityshift.game;

import java.net.*;
import java.nio.charset.StandardCharsets;

/** Receives gestures over UDP on this computer. Message: any of LEFT, RIGHT, JUMP, or NONE. */
public class GestureBridge {
    private volatile String message = "";
    private volatile long received;
    private DatagramSocket socket, video;
    private Process camera;
    /** Latest camera picture as JPEG bytes, or null. */
    public volatile byte[] frame;

    /** Receives the camera preview and starts the Python camera script. */
    public void startCamera() {
        try { video = new DatagramSocket(5006, InetAddress.getByName("127.0.0.1")); }
        catch (Exception e) { System.err.println("No camera preview: " + e.getMessage()); return; }
        Thread t = new Thread(() -> {
            byte[] buf = new byte[65000];
            while (!video.isClosed()) try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                video.receive(p);
                frame = java.util.Arrays.copyOf(buf, p.getLength());
            } catch (Exception ignored) { }
        });
        t.setDaemon(true);
        t.start();
        String script = new java.io.File("gesture/gesture_control.py").exists()
                ? "gesture/gesture_control.py" : "../gesture/gesture_control.py";
        for (String python : new String[]{"python", "py", "python3"}) try {
            camera = new ProcessBuilder(python, script)
                    .redirectOutput(ProcessBuilder.Redirect.INHERIT).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            return;
        } catch (Exception ignored) { }
        System.err.println("Python not found. Run gesture/gesture_control.py yourself.");
    }

    public GestureBridge(int port) {
        try { socket = new DatagramSocket(port, InetAddress.getByName("127.0.0.1")); }
        catch (Exception e) { System.err.println("Gesture input off: " + e.getMessage()); return; }
        Thread t = new Thread(() -> {
            byte[] buf = new byte[64];
            while (!socket.isClosed()) try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                socket.receive(p);
                message = new String(buf, 0, p.getLength(), StandardCharsets.UTF_8).trim().toUpperCase();
                received = System.currentTimeMillis();
            } catch (Exception ignored) { }
        });
        t.setDaemon(true);
        t.start();
    }

    /** Released automatically if the sender goes quiet for 0.4 s. */
    public boolean held(String gesture) {
        return System.currentTimeMillis() - received < 400 && message.contains(gesture);
    }

    public void close() {
        if (socket != null) socket.close();
        if (video != null) video.close();
        if (camera != null) camera.destroy();
    }
}
