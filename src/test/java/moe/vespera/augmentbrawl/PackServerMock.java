package moe.vespera.augmentbrawl;

import org.bukkit.packs.ResourcePack;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.UUID;

/** ServerMock doesn't implement the server.properties pack accessor. */
final class PackServerMock extends ServerMock {
    record Pack(UUID getId, String getUrl, String getHash) implements ResourcePack {
        @Override
        public boolean isRequired() {
            return false;
        }

        @Override
        public String getPrompt() {
            return null;
        }
    }

    ResourcePack pack;

    @Override
    public ResourcePack getServerResourcePack() {
        return pack;
    }
}
