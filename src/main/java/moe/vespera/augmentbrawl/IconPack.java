package moe.vespera.augmentbrawl;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Tracks the configured icon pack. Only a local server opens an embedded HTTP listener. */
final class IconPack implements AutoCloseable {
    static final UUID ID = UUID.fromString("3d36ef44-8bdb-56e1-ad1b-af258f52f962");
    static final URI URL = URI.create("http://127.0.0.1:25566/augmentbrawl/icons.zip");
    private final Set<UUID> loaded = new HashSet<>();
    private HttpServer server;
    private boolean external;

    boolean enabled() {
        return external || server != null;
    }

    boolean applied(UUID player) {
        return loaded.contains(player);
    }

    void disconnected(UUID player) {
        loaded.remove(player);
    }

    void status(UUID player, UUID pack, Status status) {
        if (!ID.equals(pack) || status == null) return;
        switch (status) {
            case SUCCESSFULLY_LOADED -> loaded.add(player);
            case DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED ->
                    loaded.remove(player);
            default -> {}
        }
    }

    void start(AugmentBrawl app) throws IOException {
        var info = app.getServer().getServerResourcePack();
        if (info == null || !ID.equals(info.getId())) return;
        String url = info.getUrl();
        String hash = info.getHash();
        try (var stream = app.getResource("brawl-icons.zip")) {
            if (stream == null) throw new IOException("내장 아이콘 ZIP이 없습니다.");
            byte[] pack = stream.readAllBytes();
            if (URL.toString().equals(url)) {
                if (!"127.0.0.1".equals(app.getServer().getIp())) return;
                listen(pack, hash, URL.getPort());
                app.getLogger().info("전용 아이콘 팩 준비 완료 · " + URL);
            } else if (trackExternal(url, pack, hash)) {
                app.getLogger().info("원격 전용 아이콘 팩 준비 완료 · SHA-1 일치");
            }
        }
    }

    boolean trackExternal(String url, byte[] zip, String checksum) throws IOException {
        if (enabled()) throw new IllegalStateException("이미 실행 중입니다.");
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (uri.getHost() == null
                || !("http".equalsIgnoreCase(uri.getScheme())
                        || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getUserInfo() != null
                || "127.0.0.1".equals(uri.getHost())
                || "localhost".equalsIgnoreCase(uri.getHost())
                || !URL.getRawPath().equals(uri.getRawPath())) return false;
        verify(zip, checksum);
        external = true;
        return true;
    }

    private static void verify(byte[] zip, String checksum) throws IOException {
        try {
            byte[] sha1 = MessageDigest.getInstance("SHA-1").digest(zip);
            if (!HexFormat.of().formatHex(sha1).equalsIgnoreCase(checksum))
                throw new IOException("서버의 resource-pack-sha1 값이 아이콘 팩과 다릅니다.");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    int listen(byte[] zip, String checksum, int port) throws IOException {
        if (enabled()) throw new IllegalStateException("이미 실행 중입니다.");
        verify(zip, checksum);
        HttpServer listener = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 8);
        listener.createContext(URL.getPath(), e -> serve(e, zip));
        listener.start();
        server = listener;
        return listener.getAddress().getPort();
    }

    private static void serve(HttpExchange e, byte[] zip) throws IOException {
        try (e) {
            if (!URL.getPath().equals(e.getRequestURI().getRawPath())) {
                e.sendResponseHeaders(404, -1);
                return;
            }
            boolean head = "HEAD".equals(e.getRequestMethod());
            if (!head && !"GET".equals(e.getRequestMethod())) {
                e.getResponseHeaders().set("Allow", "GET, HEAD");
                e.sendResponseHeaders(405, -1);
                return;
            }
            e.getResponseHeaders().set("Content-Type", "application/zip");
            e.getResponseHeaders().set("Content-Length", Integer.toString(zip.length));
            e.getResponseHeaders().set("Cache-Control", "no-cache");
            e.sendResponseHeaders(200, head ? -1 : zip.length);
            if (!head) e.getResponseBody().write(zip);
        }
    }

    @Override
    public void close() {
        if (server != null) server.stop(0);
        server = null;
        external = false;
        loaded.clear();
    }
}
