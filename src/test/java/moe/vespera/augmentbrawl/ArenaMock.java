package moe.vespera.augmentbrawl;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.weather.LightningStrikeEvent;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.block.BlockMock;
import org.mockbukkit.mockbukkit.entity.ItemDisplayMock;
import org.mockbukkit.mockbukkit.entity.LightningStrikeMock;
import org.mockbukkit.mockbukkit.entity.TextDisplayMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.UUID;
import java.util.function.Consumer;

/** MockBukkit does not yet implement billboard or visibility defaults on display entities. */
final class ArenaMock extends WorldMock {
    private final ServerMock host;
    int blockReads;

    @Override
    public BlockMock getBlockAt(int x, int y, int z) {
        blockReads++;
        return super.getBlockAt(x, y, z);
    }

    ArenaMock(ServerMock host) {
        this.host = host;
        setName("test_arena");
        host.addWorld(this);
    }

    final java.util.List<LightningStrike> bolts = new java.util.ArrayList<>();

    // Mirror Paper's pre-tracking event order. MockBukkit has no strikeLightningEffect
    // implementation.
    @Override
    public LightningStrike strikeLightningEffect(Location at) {
        var bolt =
                new LightningStrikeMock(host, UUID.randomUUID()) {
                    private boolean visible = true;
                    private int extra = 1;

                    // Paper 1.21.11 permits zero additional flashes.
                    @Override
                    public void setFlashCount(int count) {
                        extra = count;
                    }

                    @Override
                    public int getFlashCount() {
                        return extra;
                    }

                    @Override
                    public boolean isVisibleByDefault() {
                        return visible;
                    }

                    @Override
                    public void setVisibleByDefault(boolean value) {
                        visible = value;
                        if (!value)
                            for (var p : getWorld().getPlayers())
                                p.hideEntity(
                                        host.getPluginManager().getPlugin("AugmentBrawl"), this);
                    }
                };
        bolt.setEffect(true);
        bolt.setLocation(at);
        var event = new LightningStrikeEvent(this, bolt, LightningStrikeEvent.Cause.CUSTOM);
        host.getPluginManager().callEvent(event);
        if (event.isCancelled()) bolt.remove();
        else {
            host.registerEntity(bolt);
            bolts.add(bolt);
        }
        return bolt;
    }

    @Override
    public <T extends Entity> T spawn(Location at, Class<T> type, Consumer<? super T> setup) {
        if (type == ItemDisplay.class) {
            // The mock lacks these render-only setters used by flying snowballs.
            var projectile =
                    new ItemDisplayMock(host, UUID.randomUUID()) {
                        @Override
                        public void setBillboard(Billboard value) {}

                        @Override
                        public void setBrightness(Brightness value) {}

                        @Override
                        public void setTransformationMatrix(org.joml.Matrix4f matrix) {}
                    };
            projectile.setLocation(at);
            setup.accept(type.cast(projectile));
            host.registerEntity(projectile);
            return type.cast(projectile);
        }
        if (type != TextDisplay.class) return super.spawn(at, type, setup);
        var label =
                new TextDisplayMock(host, UUID.randomUUID()) {
                    private boolean visible = true;
                    private Billboard billboard;

                    @Override
                    public void setBillboard(Billboard value) {
                        billboard = value;
                    }

                    @Override
                    public Billboard getBillboard() {
                        return billboard;
                    }

                    @Override
                    public void setVisibleByDefault(boolean value) {
                        visible = value;
                        if (!value)
                            for (var viewer : getWorld().getPlayers())
                                viewer.hideEntity(
                                        host.getPluginManager().getPlugin("AugmentBrawl"), this);
                    }

                    @Override
                    public boolean isVisibleByDefault() {
                        return visible;
                    }
                };
        label.setLocation(at);
        setup.accept(type.cast(label));
        host.registerEntity(label);
        return type.cast(label);
    }
}
