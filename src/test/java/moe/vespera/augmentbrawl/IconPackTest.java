package moe.vespera.augmentbrawl;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.security.MessageDigest;
import java.util.*;

class IconPackTest {
    @Test
    void onlyThisPackCanEnableIconsForTheCurrentSession() {
        try (var pack = new IconPack()) {
            UUID user = UUID.randomUUID();
            pack.status(user, IconPack.ID, Status.ACCEPTED);
            pack.status(user, IconPack.ID, Status.DOWNLOADED);
            pack.status(user, UUID.randomUUID(), Status.SUCCESSFULLY_LOADED);
            assertFalse(pack.applied(user));
            for (Status fail :
                    List.of(
                            Status.FAILED_DOWNLOAD,
                            Status.DECLINED,
                            Status.FAILED_RELOAD,
                            Status.DISCARDED,
                            Status.INVALID_URL)) {
                pack.status(user, IconPack.ID, Status.SUCCESSFULLY_LOADED);
                assertTrue(pack.applied(user));
                pack.status(user, IconPack.ID, fail);
                assertFalse(pack.applied(user));
            }
            pack.status(user, IconPack.ID, Status.SUCCESSFULLY_LOADED);
            pack.disconnected(user);
            assertFalse(pack.applied(user));
        }
    }

    @Test
    void httpServesOnlyExactVerifiedFileOnLoopback() throws Exception {
        byte[] data = "local pack".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        try (var pack = new IconPack()) {
            assertThrows(IOException.class, () -> pack.listen(data, "1234", 0));
            assertFalse(pack.enabled());
            int port = pack.listen(data, hash, 0);
            String base = "http://127.0.0.1:" + port;
            String route = IconPack.URL.getPath();
            var u = URI.create(base + route).toURL();
            try (var body = u.openStream()) {
                assertArrayEquals(data, body.readAllBytes());
            }
            var h = (HttpURLConnection) u.openConnection();
            h.setRequestMethod("HEAD");
            assertEquals(200, h.getResponseCode());
            assertEquals(data.length, h.getContentLength());
            h.disconnect();
            for (String other : List.of("/", route + "/bad", "/server.properties")) {
                var c = (HttpURLConnection) URI.create(base + other).toURL().openConnection();
                assertEquals(404, c.getResponseCode());
                c.disconnect();
            }
            var post = (HttpURLConnection) u.openConnection();
            post.setRequestMethod("POST");
            assertEquals(405, post.getResponseCode());
            post.disconnect();
        }
    }

    @Test
    void externalPackTracksSuccessfulLoadsAndResetsOnClose() throws Exception {
        byte[] data = {1, 2, 3};
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        var pack = new IconPack();
        UUID user = UUID.randomUUID();
        try (pack) {
            assertTrue(pack.trackExternal("http://192.0.2.1/augmentbrawl/icons.zip", data, hash));
            assertTrue(pack.enabled());
            assertFalse(pack.applied(user));
            pack.status(user, IconPack.ID, Status.SUCCESSFULLY_LOADED);
            assertTrue(pack.applied(user));
        }
        assertFalse(pack.enabled());
        assertFalse(pack.applied(user));
    }

    @Test
    void rejectMismatchedExternalZipOrRoute() throws Exception {
        byte[] data = {4};
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        try (var pack = new IconPack()) {
            String url = "https://example.org/augmentbrawl/icons.zip";
            assertThrows(IOException.class, () -> pack.trackExternal(url, data, "bad"));
            for (String bad :
                    List.of(
                            IconPack.URL.toString(),
                            url + ".bak",
                            "not a url",
                            "file:///augmentbrawl/icons.zip",
                            "https://localhost/augmentbrawl/icons.zip")) {
                assertFalse(pack.trackExternal(bad, data, hash));
            }
            assertFalse(pack.enabled());
        }
    }
}
