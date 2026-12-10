package com.example.gunmod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * Дрони: ставляться на землю (ПКМ дроном по блоку), підключаються планшетом (додаток "Дрони"),
 * керуються WASD / пробіл (вгору) / Shift (вниз), камера - від першої особи дрона.
 * Вибухають при зіткненні на швидкості. X - відключитися (дрон м'яко сідає).
 */
public final class Drones {
    // ---------- пакети ----------
    public record ListReq() implements CustomPayload {
        public static final CustomPayload.Id<ListReq> ID = new CustomPayload.Id<>(GunMod.id("drone_list_req"));
        public static final PacketCodec<RegistryByteBuf, ListReq> CODEC = PacketCodec.unit(new ListReq());
        @Override public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ListData(String data) implements CustomPayload {
        public static final CustomPayload.Id<ListData> ID = new CustomPayload.Id<>(GunMod.id("drone_list"));
        public static final PacketCodec<RegistryByteBuf, ListData> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, ListData::data, ListData::new);
        @Override public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Connect(String id) implements CustomPayload {
        public static final CustomPayload.Id<Connect> ID = new CustomPayload.Id<>(GunMod.id("drone_connect"));
        public static final PacketCodec<RegistryByteBuf, Connect> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, Connect::id, Connect::new);
        @Override public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Recall(String id) implements CustomPayload {
        public static final CustomPayload.Id<Recall> ID = new CustomPayload.Id<>(GunMod.id("drone_recall"));
        public static final PacketCodec<RegistryByteBuf, Recall> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, Recall::id, Recall::new);
        @Override public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Keys(int mask) implements CustomPayload {
        public static final CustomPayload.Id<Keys> ID = new CustomPayload.Id<>(GunMod.id("drone_keys"));
        public static final PacketCodec<RegistryByteBuf, Keys> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, Keys::mask, Keys::new);
        @Override public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Exit() implements CustomPayload {
        public static final CustomPayload.Id<Exit> ID = new CustomPayload.Id<>(GunMod.id("drone_exit"));
        public static final PacketCodec<RegistryByteBuf, Exit> CODEC = PacketCodec.unit(new Exit());
        @Override public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
    }

    /** entityId+1 камери дрона; 0 - повернути камеру гравцеві. */
    public record Cam(int entityIdPlusOne) implements CustomPayload {
        public static final CustomPayload.Id<Cam> ID = new CustomPayload.Id<>(GunMod.id("drone_cam"));
        public static final PacketCodec<RegistryByteBuf, Cam> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, Cam::entityIdPlusOne, Cam::new);
        @Override public CustomPayload.Id<? extends CustomPayload> getId() { return ID; }
    }

    // ---------- дані ----------
    /** max - макс. швидкість (блоків/тік), power - сила вибуху, bat - політ у тіках. */
    private record Type(String name, double max, float power, int bat) {}

    private static final Map<String, Type> TYPES = new HashMap<>();
    static {
        TYPES.put("drone_sun_octa", new Type("P1 Sun Octa", 1.1, 3.0f, 20 * 240));
        TYPES.put("drone_octopus", new Type("Octopus-100", 0.6, 5.0f, 20 * 300));
        TYPES.put("drone_sting", new Type("Sting", 1.4, 4.0f, 20 * 150));
        TYPES.put("drone_merops", new Type("Merops", 1.0, 3.5f, 20 * 200));
    }

    private static final double CONNECT_RANGE = 64, MAX_RANGE = 160;

    private static final class Drone {
        UUID id, cam, pilot;
        String type;
        ServerWorld world;
        double x, y, z, vx, vy, vz;
        float yaw, pitch;
        int battery, keys;
        boolean landed = true;
    }

    private static final Map<UUID, Drone> ALL = new HashMap<>();

    public static boolean isDrone(String id) {
        return TYPES.containsKey(id);
    }

    // ---------- допоміжне ----------
    private static void run(ServerWorld w, Vec3d at, String cmd) {
        ServerCommandSource src = w.getServer().getCommandSource().withWorld(w).withPosition(at).withSilent();
        w.getServer().getCommandManager().executeWithPrefix(src, cmd);
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static String uuidNbt(UUID u) {
        long m = u.getMostSignificantBits(), l = u.getLeastSignificantBits();
        return "[I;" + (int) (m >> 32) + "," + (int) m + "," + (int) (l >> 32) + "," + (int) l + "]";
    }

    private static void summon(ServerWorld w, UUID id, String itemId, double x, double y, double z, float yaw, float scale) {
        String item = itemId == null ? "" : ",item:{id:\"gunmod:" + itemId + "\",count:1}";
        run(w, new Vec3d(x, y, z), "summon item_display " + f(x) + " " + f(y) + " " + f(z)
            + " {UUID:" + uuidNbt(id) + ",Tags:[\"gunmod_drone\"]" + item + ",item_display:\"none\",teleport_duration:2,"
            + "Rotation:[" + f(yaw) + "f,0f],transformation:{left_rotation:[0f,1f,0f,0f],right_rotation:[0f,0f,0f,1f],"
            + "translation:[0f,0f,0f],scale:[" + f(scale) + "f," + f(scale) + "f," + f(scale) + "f]}}");
    }

    private static boolean holdsTablet(PlayerEntity p) {
        return p.getMainHandStack().isOf(ModContent.TABLET) || p.getOffHandStack().isOf(ModContent.TABLET);
    }

    // ---------- встановлення ----------
    public static void place(ServerWorld w, PlayerEntity player, ItemStack stack, String type, BlockPos pos) {
        Type t = TYPES.get(type);
        if (t == null) return;
        Drone d = new Drone();
        d.id = UUID.randomUUID();
        d.type = type;
        d.world = w;
        d.x = pos.getX() + 0.5;
        d.y = pos.getY() + 0.5;
        d.z = pos.getZ() + 0.5;
        d.yaw = player.getYaw() + 180f;
        d.battery = t.bat();
        summon(w, d.id, type, d.x, d.y, d.z, d.yaw, 1.6f);
        ALL.put(d.id, d);
        if (!player.isCreative()) stack.decrement(1);
        player.sendMessage(Text.literal("Дрон " + t.name() + " на землі. Візьміть планшет і підключіть його.")
            .formatted(net.minecraft.util.Formatting.YELLOW), true);
    }

    // ---------- підключення ----------
    private static Drone find(String id) {
        try {
            return ALL.get(UUID.fromString(id));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void connect(ServerPlayerEntity p, String id) {
        Drone d = find(id);
        if (d == null || d.world != p.getWorld() || !holdsTablet(p)) return;
        if (d.pilot != null) {
            p.sendMessage(Text.literal("Дрон уже керується").formatted(net.minecraft.util.Formatting.RED), true);
            return;
        }
        if (p.getPos().distanceTo(new Vec3d(d.x, d.y, d.z)) > CONNECT_RANGE) {
            p.sendMessage(Text.literal("Дрон занадто далеко").formatted(net.minecraft.util.Formatting.RED), true);
            return;
        }
        for (Drone o : ALL.values()) if (p.getUuid().equals(o.pilot)) release(o, p);
        if (d.battery <= 0) {
            p.sendMessage(Text.literal("Дрон розряджений").formatted(net.minecraft.util.Formatting.RED), true);
            return;
        }
        d.pilot = p.getUuid();
        d.landed = false;
        d.y += 0.3;
        d.keys = 0;
        d.cam = UUID.randomUUID();
        summon(d.world, d.cam, null, d.x, d.y, d.z, d.yaw, 1.0f);
        Entity cam = d.world.getEntity(d.cam);
        if (cam == null) {
            d.pilot = null;
            return;
        }
        ServerPlayNetworking.send(p, new Cam(cam.getId() + 1));
        p.sendMessage(Text.literal("Підключено. WASD - політ, Пробіл/Shift - вгору/вниз, X - відключитись")
            .formatted(net.minecraft.util.Formatting.GREEN), true);
    }

    private static void release(Drone d, ServerPlayerEntity p) {
        d.pilot = null;
        d.keys = 0;
        if (d.cam != null) {
            Entity c = d.world.getEntity(d.cam);
            if (c != null) c.discard();
            d.cam = null;
        }
        if (p != null) {
            ServerPlayNetworking.send(p, new Cam(0));
            p.sendMessage(Text.literal("Дрон відключено").formatted(net.minecraft.util.Formatting.YELLOW), true);
        }
    }

    private static void recall(ServerPlayerEntity p, String id) {
        Drone d = find(id);
        if (d == null || d.world != p.getWorld() || d.pilot != null) return;
        if (p.getPos().distanceTo(new Vec3d(d.x, d.y, d.z)) > 16) {
            p.sendMessage(Text.literal("Підійдіть до дрона ближче (16 блоків)").formatted(net.minecraft.util.Formatting.RED), true);
            return;
        }
        ItemStack back = new ItemStack(ModContent.DRONES.get(d.type));
        if (!p.giveItemStack(back)) p.dropItem(back, false);
        Entity e = d.world.getEntity(d.id);
        if (e != null) e.discard();
        ALL.remove(d.id);
    }

    private static void sendList(ServerPlayerEntity p) {
        StringBuilder sb = new StringBuilder();
        for (Drone d : ALL.values()) {
            if (d.world != p.getWorld()) continue;
            double dist = p.getPos().distanceTo(new Vec3d(d.x, d.y, d.z));
            if (dist > CONNECT_RANGE && !p.getUuid().equals(d.pilot)) continue;
            Type t = TYPES.get(d.type);
            if (sb.length() > 0) sb.append(';');
            sb.append(d.id).append(',').append(d.type).append(',').append((int) dist).append(',')
                .append(d.battery * 100 / t.bat()).append(',').append(d.pilot != null ? "F" : "L");
        }
        ServerPlayNetworking.send(p, new ListData(sb.toString()));
    }

    // ---------- вибух ----------
    private static void explode(Drone d, ServerPlayerEntity pilot) {
        Type t = TYPES.get(d.type);
        Entity e = d.world.getEntity(d.id);
        if (e != null) e.discard();
        release(d, pilot);
        ALL.remove(d.id);
        d.world.createExplosion(null, d.x, d.y, d.z, t.power(), false, World.ExplosionSourceType.TNT);
    }

    // ---------- симуляція ----------
    private static Box boxAt(double x, double y, double z) {
        return new Box(x - 0.3, y - 0.15, z - 0.3, x + 0.3, y + 0.15, z + 0.3);
    }

    private static void step(Drone d) {
        ServerWorld w = d.world;
        Entity ent = w.getEntity(d.id);
        if (ent == null) {
            if (d.pilot != null) {
                ServerPlayerEntity p0 = w.getServer().getPlayerManager().getPlayer(d.pilot);
                release(d, p0);
            }
            ALL.remove(d.id);
            return;
        }
        Type t = TYPES.get(d.type);
        ServerPlayerEntity pilot = d.pilot == null ? null : w.getServer().getPlayerManager().getPlayer(d.pilot);
        if (d.pilot != null && (pilot == null || pilot.isRemoved() || pilot.getWorld() != w || !holdsTablet(pilot)
            || pilot.getPos().distanceTo(new Vec3d(d.x, d.y, d.z)) > MAX_RANGE || d.battery <= 0)) {
            boolean low = d.battery <= 0;
            release(d, pilot);
            pilot = null;
            if (low) d.landed = false;
        }
        Vec3d v = new Vec3d(d.vx, d.vy, d.vz);
        if (pilot != null) {
            d.yaw = pilot.getYaw();
            d.pitch = pilot.getPitch();
            double yr = Math.toRadians(d.yaw), pr = Math.toRadians(d.pitch);
            Vec3d fwd = new Vec3d(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
            Vec3d right = new Vec3d(-Math.cos(yr), 0, -Math.sin(yr));
            double a = t.max() * 0.087;
            Vec3d acc = Vec3d.ZERO;
            if ((d.keys & 1) != 0) acc = acc.add(fwd);
            if ((d.keys & 2) != 0) acc = acc.subtract(fwd);
            if ((d.keys & 4) != 0) acc = acc.subtract(right);
            if ((d.keys & 8) != 0) acc = acc.add(right);
            if ((d.keys & 16) != 0) acc = acc.add(0, 1, 0);
            if ((d.keys & 32) != 0) acc = acc.add(0, -1, 0);
            if (acc.lengthSquared() > 0) v = v.add(acc.normalize().multiply(a));
            v = v.multiply(0.92);
            if (v.length() > t.max()) v = v.normalize().multiply(t.max());
            d.battery--;
            // гравець стоїть на місці
            pilot.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 6, 6, true, false, false));
            pilot.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 6, 128, true, false, false));
            if (d.battery % 5 == 0) {
                double dist = pilot.getPos().distanceTo(new Vec3d(d.x, d.y, d.z));
                pilot.sendMessage(Text.literal(String.format(Locale.ROOT, "%s | Батарея %d%% | Швидкість %.0f км/год | Дистанція %.0f м | Висота Y %.0f",
                    t.name(), d.battery * 100 / t.bat(), v.length() * 20 * 3.6, dist, d.y)), true);
            }
        } else if (!d.landed) {
            v = new Vec3d(v.x * 0.8, Math.max(v.y - 0.02, -0.1), v.z * 0.8);
        } else {
            v = Vec3d.ZERO;
            d.battery = Math.min(t.bat(), d.battery + 2);
        }
        double sp = v.length();
        if (!w.isSpaceEmpty(boxAt(d.x, d.y, d.z))) {
            d.y += 0.12; // вибратись із блока
            v = Vec3d.ZERO;
            sp = 0;
        }
        if (sp > 1e-4) {
            Vec3d to = new Vec3d(d.x + v.x, d.y + v.y, d.z + v.z);
            boolean hitEntity = pilot != null && sp >= 0.25 && !w.getOtherEntities(null, new Box(to, to).expand(0.8),
                e -> e instanceof LivingEntity && e.isAlive() && !e.getUuid().equals(d.pilot)).isEmpty();
            boolean blocked = false;
            double nx = d.x + v.x;
            if (w.isSpaceEmpty(boxAt(nx, d.y, d.z))) d.x = nx; else { blocked = true; v = new Vec3d(0, v.y, v.z); }
            double ny = d.y + v.y;
            if (w.isSpaceEmpty(boxAt(d.x, ny, d.z))) d.y = ny; else {
                blocked = true;
                if (d.pilot == null && v.y < 0) d.landed = true;
                v = new Vec3d(v.x, 0, v.z);
            }
            double nz = d.z + v.z;
            if (w.isSpaceEmpty(boxAt(d.x, d.y, nz))) d.z = nz; else { blocked = true; v = new Vec3d(v.x, v.y, 0); }
            if (pilot != null && ((blocked && sp >= 0.3) || hitEntity)) {
                explode(d, pilot);
                return;
            }
        }
        d.vx = v.x;
        d.vy = v.y;
        d.vz = v.z;
        ent.refreshPositionAndAngles(d.x, d.y, d.z, d.yaw, d.pitch);
        if (d.cam != null) {
            Entity c = w.getEntity(d.cam);
            if (c != null) {
                double yr = Math.toRadians(d.yaw), pr = Math.toRadians(d.pitch);
                Vec3d fwd = new Vec3d(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
                Vec3d o = new Vec3d(d.x, d.y, d.z);
                Vec3d tgt = o.add(fwd.multiply(0.5));
                BlockHitResult ch = w.raycast(new RaycastContext(o, tgt, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, c));
                if (ch.getType() != HitResult.Type.MISS) tgt = o; // камера не заходить у блоки
                c.refreshPositionAndAngles(tgt.x, tgt.y, tgt.z, d.yaw, d.pitch);
            }
        }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(ListReq.ID, ListReq.CODEC);
        PayloadTypeRegistry.playC2S().register(Connect.ID, Connect.CODEC);
        PayloadTypeRegistry.playC2S().register(Recall.ID, Recall.CODEC);
        PayloadTypeRegistry.playC2S().register(Keys.ID, Keys.CODEC);
        PayloadTypeRegistry.playC2S().register(Exit.ID, Exit.CODEC);
        PayloadTypeRegistry.playS2C().register(ListData.ID, ListData.CODEC);
        PayloadTypeRegistry.playS2C().register(Cam.ID, Cam.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ListReq.ID, (payload, context) -> sendList(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(Connect.ID, (payload, context) -> {
            connect(context.player(), payload.id());
            sendList(context.player());
        });
        ServerPlayNetworking.registerGlobalReceiver(Recall.ID, (payload, context) -> {
            recall(context.player(), payload.id());
            sendList(context.player());
        });
        ServerPlayNetworking.registerGlobalReceiver(Keys.ID, (payload, context) -> {
            for (Drone d : ALL.values()) if (context.player().getUuid().equals(d.pilot)) d.keys = payload.mask();
        });
        ServerPlayNetworking.registerGlobalReceiver(Exit.ID, (payload, context) -> {
            for (Drone d : new ArrayList<>(ALL.values())) {
                if (context.player().getUuid().equals(d.pilot)) release(d, context.player());
            }
        });
        ServerTickEvents.END_WORLD_TICK.register(w -> {
            if (ALL.isEmpty()) return;
            for (Drone d : new ArrayList<>(ALL.values())) {
                if (d.world == w) step(d);
            }
        });
    }

    private Drones() {}
}
