package com.injuryadaptation.client;

import com.injuryadaptation.client.sound.*;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.wounds.*;
import java.io.FileWriter;
import java.nio.file.*;
import java.util.*;
import net.adinvas.prototype_pain.client.gui.*;
import net.adinvas.prototype_pain.limbs.*;
import com.injuryadaptation.rope.Ropes;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = "injury_adaptation", value = Dist.CLIENT)
public class DevTest {
    static final Minecraft mc = Minecraft.getInstance();
    static final boolean DEEP = true;
    static boolean made, planned; static int wait;
    static final Deque<Runnable> steps = new ArrayDeque<>();
    static void log(String s) { try (FileWriter w = new FileWriter("testlog.txt", true)) { w.write(s + "\n"); } catch (Exception e) {} }
    static ServerPlayer sp() { return mc.getSingleplayerServer().getPlayerList().getPlayers().get(0); }
    static void server(Runnable r) { steps.add(() -> { mc.getSingleplayerServer().execute(() -> { try { r.run(); } catch (Throwable t) { log("FAIL " + t); } }); wait = 8; }); }
    static void cmd(String c) { server(() -> mc.getSingleplayerServer().getCommands().performPrefixedCommand(sp().createCommandSourceStack().withPermission(4).withSuppressedOutput(), c)); }
    static void run(Runnable r) { steps.add(r); }
    static void pause(int t) { steps.add(() -> wait = t); }
    static void shot(String n) { pause(6); steps.add(() -> { Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), c -> {}); wait = 4; }); }
    static PlayerHealthData data() { return Wounds.health(sp()).get(); }
    static PlayerHealthData cdata() { return Wounds.health(mc.player).get(); }
    static String wounds(PlayerHealthData d) { StringBuilder b = new StringBuilder(); for (Limb l : Limb.values()) if (Wounds.severity(d, l) > 0) b.append(String.format("%s burn %.0f frost %.0f muscle %.0f skin %.0f pain %.0f; ", l, Wounds.burn(d, l), Wounds.frostbite(d, l), d.getLimbMuscleHealth(l), d.getLimbSkinHealth(l), d.getLimbPain(l))); return b.toString(); }
    static void heal() { server(() -> { data().resetToDefaults(); data().setOxygen(100); data().setBrainHealth(100); data().setContiousness(100); sp().setHealth(20); sp().clearFire(); sp().invulnerableTime = 0; }); }
    static boolean limp() { try { return (Boolean) Class.forName("com.raiiiden.ragdollifiedreactions.server.ServerRagdolls").getMethod("isRagdolled", net.minecraft.world.entity.player.Player.class).invoke(null, sp()); } catch (Throwable t) { return false; } }
    static void watchLimp(String n, int ticks) { StringBuilder b = new StringBuilder(); for (int i = 0; i < ticks; i += 5) { pause(4); run(() -> b.append(limp() ? "L" : ".")); } run(() -> log("RAGDOLL " + n + " (each mark is 5 ticks): " + b)); }
    static LimbWidget widget(Limb l) { for (var c : mc.screen.children()) if (c instanceof LimbWidget w && w.getLimb() == l) return w; return null; }
    static ItemWidget sword() { for (var c : mc.screen.children()) if (c instanceof ItemWidget w && w.getStack().getItem() instanceof SwordItem) return w; return null; }

    static void mouse(double x, double y) { try { double sc = mc.getWindow().getGuiScale(); for (String[] f : new String[][] {{"xpos"}, {"ypos"}}) { var d = MouseHandler.class.getDeclaredField(f[0]); d.setAccessible(true); d.set(mc.mouseHandler, (f[0].equals("xpos") ? x : y) * sc); } } catch (Exception e) { log("FAIL " + e); } }
    static final Block DS(String n) { return ForgeRegistries.BLOCKS.getValue(new ResourceLocation("deeperslate", n)); }
    static int count(Block b, int r) { int n = 0; for (BlockPos p : BlockPos.betweenClosed(sp().blockPosition().offset(-r, -4, -r), sp().blockPosition().offset(r, 14, r))) if (sp().level().getBlockState(p).is(b)) n++; return n; }
    static int G;
    static ItemStack use(String item, Limb l) { ItemStack i = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("prototype_pain", item))); i.getItem().onCraftedBy(i, sp().level(), sp()); return ((net.adinvas.prototype_pain.item.ISimpleMedicalUsable) i.getItem()).onMedicalUse(l, sp(), sp(), i); }
    static void flat() {
        cmd("gamerule naturalRegeneration false"); server(() -> { G = sp().level().getMinBuildHeight() + 4; log("GROUND " + G); sp().teleportTo(0.5, G, 0.5); }); pause(60);
        for (float t : new float[] {31, 29}) { heal(); cmd("fillbiome ~-14 ~-3 ~-14 ~14 ~14 ~14 minecraft:frozen_peaks"); server(() -> data().setTemperature(t)); for (int i = 0; i < 10; i++) { pause(16); server(() -> data().setTemperature(t)); } server(() -> log("FROST at body " + t + ", 12 s: " + wounds(data()))); }
        cmd("fillbiome ~-14 ~-3 ~-14 ~14 ~14 ~14 minecraft:plains");
        for (float t : new float[] {31, 36.6F}) { heal(); server(() -> { Wounds.addFrostbite(data(), Limb.LEFT_HAND, 28); Wounds.addFrostbite(data(), Limb.RIGHT_HAND, 50); }); for (int i = 0; i < 8; i++) { server(() -> data().setTemperature(t)); pause(16); } server(() -> log("RECOVER about 10 s at body " + t + ": hand with 28 -> " + Wounds.frostbite(data(), Limb.LEFT_HAND) + ", hand with 50 -> " + Wounds.frostbite(data(), Limb.RIGHT_HAND))); }
    }
    static int hanging() { int n = 0; for (BlockPos p : BlockPos.betweenClosed(sp().blockPosition().offset(-14, 9, -14), sp().blockPosition().offset(14, 12, 14))) if (sp().level().getBlockState(p).is(DS("deeperslate_gravel"))) n++; return n; }
    static void cmdNow(String c) { mc.getSingleplayerServer().getCommands().performPrefixedCommand(sp().createCommandSourceStack().withPermission(4).withSuppressedOutput(), c); }
    static String active() { try { var f = PlayerSounds.class.getDeclaredField("playing"); f.setAccessible(true); var s = (net.minecraft.client.resources.sounds.SoundInstance) f.get(null); return "active " + (s != null && mc.getSoundManager().isActive(s)); } catch (Exception e) { return "" + e; } }
    static boolean cutting; static long cutStart; static long cutTook = -1;
    static void cut() { if (mc.screen instanceof AmputationScreen s) { long t = mc.level.getGameTime(); s.mouseMoved(s.width / 2.0 + Math.sin(t * 0.6) * 70, s.height / 2.0 + 90); cutTook = t - cutStart; } }

    static BlockPos cave(int lo, int hi) {
        BlockPos best = null; int bestAir = -1; int ox = sp().getBlockX(), oz = sp().getBlockZ();
        for (int x = -70; x < 70; x += 5) for (int z = -70; z < 70; z += 5) for (int y = lo; y < hi; y += 3) { BlockPos p = new BlockPos(ox + x, y, oz + z); Level l = sp().level(); if (!l.isEmptyBlock(p) || !l.isEmptyBlock(p.above())) continue; BlockPos f = p; int d = 0; while (l.isEmptyBlock(f.below()) && d++ < 6) f = f.below(); if (d >= 6 || !l.getBlockState(f.below()).isSolidRender(l, f.below())) continue;
            int air = 0; for (BlockPos q : BlockPos.betweenClosed(f.offset(-8, 0, -8), f.offset(8, 6, 8))) if (l.isEmptyBlock(q)) air++; if (air > bestAir) { bestAir = air; best = f; } }
        log("CAVE " + lo + ".." + hi + " at " + best + " open " + bestAir); return best;
    }
    static final BlockPos[] spot = new BlockPos[1];
    static float yaw() { float best = 0; double far = 0; for (int a = 0; a < 360; a += 15) { double r = Math.toRadians(a); double d = 0; while (d < 40 && sp().level().isEmptyBlock(BlockPos.containing(spot[0].getX() + .5 - Math.sin(r) * d, spot[0].getY() + 1.6, spot[0].getZ() + .5 + Math.cos(r) * d))) d += .5; if (d > far) { far = d; best = a; } } return best; }
    static Process film; static long t0; static float baseYaw, panFrom, panTo, pitchA, pitchB; static int panMs; static boolean panning;
    static void rec(String n) { run(() -> { try { film = new ProcessBuilder("bash", "-c", "exec ffmpeg -y -loglevel error -thread_queue_size 1024 -f x11grab -framerate 30 -video_size 960x540 -i :7+0,0 -thread_queue_size 1024 -f pulse -i film.monitor -c:v libx264 -preset ultrafast -crf 12 -c:a pcm_s16le " + n + ".mkv 2> " + n + ".log").start(); } catch (Exception e) { log("FAIL " + e); } }); pause(30); }
    static void cutFilm() { run(() -> { try { film.getOutputStream().write('q'); film.getOutputStream().flush(); film.waitFor(20, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception e) { log("FAIL " + e); } }); pause(10); }
    static void pan(float from, float to, float p1, float p2, int ms) { run(() -> { panFrom = from; panTo = to; pitchA = p1; pitchB = p2; panMs = ms; t0 = System.currentTimeMillis(); panning = true; }); }
    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e) { if (e.phase != TickEvent.Phase.START || !panning || mc.player == null) return; double f = Math.min(1, (System.currentTimeMillis() - t0) / (double) panMs); f = f * f * (3 - 2 * f); float y = (float) (baseYaw + panFrom + (panTo - panFrom) * f), p = (float) (pitchA + (pitchB - pitchA) * f); if (cam == null) return; cam.setYRot(y); cam.yRotO = y; cam.setXRot(p); cam.xRotO = p; }
    static int rocks() { return sp().level().getEntitiesOfClass(com.deeperslate.hazard.FallingRock.class, sp().getBoundingBox().inflate(30)).size(); }
    static void watch(String n, int secs) { for (int i = 1; i <= secs; i++) { int k = i; pause(11); server(() -> log(n + " " + k + " s: rocks " + rocks() + " fps " + mc.getFps() + " limp " + limp() + " conscious " + (int) data().getContiousness())); } }
    static final BlockPos[] shaft = new BlockPos[1];
    static void survey() {
        var level = sp().serverLevel(); var src = level.getChunkSource(); var gen = src.getGenerator(); var state = src.getGeneratorState(); var reg = level.registryAccess();
        Map<String, int[]> n = new TreeMap<>(); double near = 1e18;
        for (var set : reg.registryOrThrow(Registries.STRUCTURE_SET)) for (int x = -50; x <= 50; x++) for (int z = -50; z <= 50; z++) {
            if (!set.placement().isStructureChunk(state, x, z)) continue;
            for (var entry : set.structures()) { var st = entry.structure().value(); String id = entry.structure().unwrapKey().get().location().toString();
                var start = st.generate(reg, gen, gen.getBiomeSource(), state.randomState(), level.getStructureManager(), state.getLevelSeed(), new ChunkPos(x, z), 0, level, st.biomes()::contains);
                if (!start.isValid()) continue; var b = start.getBoundingBox(); int y = b.minY(); n.computeIfAbsent(id, k -> new int[4])[y < -146 ? 3 : y < -42 ? 2 : y < 40 ? 1 : 0]++;
                if (id.equals("deeperslate:deep_mineshaft")) { if (b.maxY() > -146 || b.minY() < -250) log("FAIL bounds " + b); double d = (double) x * x + z * z; if (d < near) { near = d; var c = start.getPieces().get(0).getBoundingBox().getCenter(); shaft[0] = c; } }
                break; } }
        n.forEach((k, v) -> log("STRUCT " + k + " surface " + v[0] + " stone " + v[1] + " deepslate " + v[2] + " deeperslate " + v[3])); log("SHAFT nearest " + shaft[0]);
    }
    static void blocks(String name) {
        var level = sp().serverLevel(); Map<String, Integer> n = new TreeMap<>(); int chunks = 0; int cx = sp().chunkPosition().x, cz = sp().chunkPosition().z; List<BlockPos> rails = new ArrayList<>();
        for (int x = cx - 8; x <= cx + 8; x++) for (int z = cz - 8; z <= cz + 8; z++) { if (!level.hasChunk(x, z)) continue; var c = level.getChunkSource().getChunkNow(x, z); if (c == null) continue; chunks++;
            for (BlockPos p : BlockPos.betweenClosed(x * 16, -252, z * 16, x * 16 + 15, -147, z * 16 + 15)) { BlockState b = c.getBlockState(p); if (b.isAir() || b.is(DS("deeperslate"))) continue; String id = ForgeRegistries.BLOCKS.getKey(b.getBlock()).getPath(); if (id.matches("dark_oak.*|oak_.*|rail|cobweb|spawner|chest|budding_amethyst|bone_block|mossy_cobblestone|iron_chain|chain|torch|wall_torch")) n.merge(id, 1, Integer::sum); if (id.equals("dark_oak_fence")) rails.add(p.immutable()); if (id.equals("spawner")) log("SPAWNER at " + p.immutable()); } }
        log("BLOCKS " + name + " chunks " + chunks + ": " + n); found = rails;
    }
    static List<BlockPos> found = List.of();
    static volatile boolean ready;
    static void sync(Runnable r) { run(() -> { ready = false; mc.getSingleplayerServer().execute(() -> { try { r.run(); } catch (Throwable t) { log("FAIL " + t); } ready = true; }); }); steps.add(new Runnable() { public void run() { if (!ready) { steps.addFirst(this); wait = 5; } } }); }
    static void load() { var c = sp().chunkPosition(); for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) sp().level().getChunk(c.x + x, c.z + z); }
    static final String MODE = String.valueOf(System.getenv("DEV_MODE"));
    static long gen;
    static void go(int x, int y, int z, int r) { sync(() -> { sp().teleportTo(x, y, z); gen = System.currentTimeMillis(); var c = sp().chunkPosition(); int n = 0; for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) { sp().level().getChunk(c.x + a, c.z + b); n++; } log("LOADED " + n + " chunks at " + x + " " + z + " in " + (System.currentTimeMillis() - gen) + " ms"); }); }
    static String column(int x, int z) { StringBuilder b = new StringBuilder(); var l = sp().level(); String last = ""; for (int y = l.getMinBuildHeight(); y < 70; y++) { BlockState s = l.getBlockState(new BlockPos(x, y, z)); String id = s.isAir() ? "-" : ForgeRegistries.BLOCKS.getKey(s.getBlock()).getPath(); if (!id.equals(last) && b.length() < 700) b.append(" ").append(y).append(":").append(id); last = id; } return b.toString(); }
    static void old() {
        cmd("gamemode spectator"); go(0, 100, 0, 5); sync(() -> { log("OLD min " + sp().level().getMinBuildHeight() + " biome " + sp().level().getBiome(new BlockPos(8, -200, 8)).unwrapKey().get().location() + column(8, 8)); log("OLD surface " + sp().level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 8, 8)); for (int x = -60; x < 60; x += 16) sp().level().setBlockAndUpdate(new BlockPos(x, -180, 3), Blocks.GOLD_BLOCK.defaultBlockState()); }); pause(60);
    }
    static void upgrade() {
        cmd("gamemode spectator"); go(0, 100, 0, 8);
        sync(() -> { var l = sp().level(); log("NEW min " + l.getMinBuildHeight() + " biome " + l.getBiome(new BlockPos(8, -200, 8)).unwrapKey().get().location() + " below " + l.getBiome(new BlockPos(8, -400, 8)).unwrapKey().get().location() + column(8, 8)); log("NEW surface " + l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 8, 8)); int gold = 0; for (int x = -60; x < 60; x += 16) if (l.getBlockState(new BlockPos(x, -180, 3)).is(Blocks.GOLD_BLOCK)) gold++; log("GOLD kept " + gold + " of 8");
            int filled = 0, fresh = 0, holes = 0, oldBedrock = 0, floorless = 0, badHeight = 0; for (int cx = -8; cx <= 8; cx++) for (int cz = -8; cz <= 8; cz++) { var c = l.getChunk(cx, cz); int air = 0; for (BlockPos p : BlockPos.betweenClosed(cx * 16, -500, cz * 16, cx * 16 + 15, -260, cz * 16 + 15)) if (c.getBlockState(p).isAir()) air++; if (air == 0) filled++; else fresh++; for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) { int wx = cx * 16 + x, wz = cz * 16 + z; if (!c.getBlockState(new BlockPos(wx, -512, wz)).is(Blocks.BEDROCK)) floorless++; for (int y = -256; y < -249; y++) if (c.getBlockState(new BlockPos(wx, y, wz)).is(Blocks.BEDROCK)) oldBedrock++; int h = c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, wx, wz); if (c.getBlockState(new BlockPos(wx, h, wz)).isAir()) badHeight++; } }
            log("CHUNKS old filled " + filled + " new " + fresh + " columns without floor " + floorless + " old bedrock left " + oldBedrock + " wrong surface " + badHeight); });
        cmd("tp @s 40 -300 40"); pause(100); cmd("save-all"); pause(60);
    }
    static BlockPos gasAt, iceAt;
    static void count(String name, int r) { sync(() -> { var l = sp().serverLevel(); int cx = sp().chunkPosition().x, cz = sp().chunkPosition().z, gas = 0, ice = 0, danger = 0, all = 0, inDanger = 0, chunks = 0; Map<Integer, Integer> spread = new TreeMap<>(); Map<Long, Integer> iceBy = new HashMap<>(), gasBy = new HashMap<>(); BlockPos bestIce = null, bestGas = null;
            for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) { var c = l.getChunk(x, z); chunks++; for (BlockPos p : BlockPos.betweenClosed(x * 16, -508, z * 16, x * 16 + 15, -147, z * 16 + 15)) { BlockState b = c.getBlockState(p); boolean g = b.is(DS("cave_gas")), i = b.is(DS("thin_ice")); if ((p.getX() & 7) == 0 && (p.getZ() & 7) == 0 && (p.getY() & 7) == 0) { all++; if (com.deeperslate.world.Danger.isDangerous(l.getSeed(), p)) danger++; } if (g || i) { if (com.deeperslate.world.Danger.isDangerous(l.getSeed(), p)) inDanger++; if (g) { gas++; if (l.isEmptyBlock(p.above(4)) && !l.getBlockState(p.below()).isAir()) { int n = gasBy.merge(new BlockPos(p.getX() >> 3, p.getY() >> 3, p.getZ() >> 3).asLong(), 1, Integer::sum); if (n > 12 && bestGas == null) bestGas = p.immutable(); } } else { ice++; int n = iceBy.merge(new BlockPos(p.getX() >> 3, p.getY(), p.getZ() >> 3).asLong(), 1, Integer::sum); if (n > 14 && bestIce == null && l.isEmptyBlock(p.above(2)) && l.isEmptyBlock(p.below(4))) bestIce = p.immutable(); } } } }
            if (bestGas != null) gasAt = bestGas; if (bestIce != null) iceAt = bestIce; log("HAZARDS " + name + " chunks " + chunks + " gas " + gas + " ice " + ice + " share on dangerous ground " + (gas + ice == 0 ? 0 : inDanger * 100 / (gas + ice)) + "% dangerous " + danger * 100 / all + "% gasAt " + gasAt + " iceAt " + iceAt); }); }
    static void lookFrom(java.util.function.Supplier<BlockPos> at, int dist, int up, String n) { sync(() -> { BlockPos t = at.get(); if (t == null) return; double best = -1; int ang = 0; for (int a = 0; a < 360; a += 20) { double r = Math.toRadians(a); double d = 0; while (d < dist && sp().level().getBlockState(BlockPos.containing(t.getX() + .5 + Math.sin(r) * d, t.getY() + 1.5 + up * d / dist, t.getZ() + .5 - Math.cos(r) * d)).isAir()) d += .5; if (d > best) { best = d; ang = a; } } double r = Math.toRadians(ang), d = Math.max(1, best - 1); sp().connection.teleport(t.getX() + .5 + Math.sin(r) * d, t.getY() - .3 + up * d / dist, t.getZ() + .5 - Math.cos(r) * d, ang, (float) Math.toDegrees(Math.atan2(up, dist)) + 6); }); pause(120); shot(n); }
    static void state(String n) { sync(() -> log(n + ": oxygen " + data().getOxygen() + " chest pain " + data().getLimbPain(Limb.CHEST) + " muscle " + data().getLimbMuscleHealth(Limb.CHEST) + " skin " + data().getLimbSkinHealth(Limb.CHEST) + " head pain " + data().getLimbPain(Limb.HEAD) + " leg muscle " + data().getLimbMuscleHealth(Limb.LEFT_LEG) + " health " + sp().getHealth() + " y " + sp().getY() + " fire " + sp().isOnFire() + " in gas " + com.deeperslate.hazard.Gas.isBreathing(sp()))); }
    static void box() { cmd("gamemode creative"); cmd("tp @s 0 200 0"); cmd("fill -8 199 -8 8 212 8 deeperslate:deeperslate hollow"); cmd("fill -7 200 -7 7 211 7 air"); }
    static int gasLeft() { int n = 0; for (BlockPos p : BlockPos.betweenClosed(-40, 180, -40, 40, 215, 40)) if (sp().level().getBlockState(p).is(DS("cave_gas"))) n++; return n; }
    static int broken() { int n = 0; for (BlockPos p : BlockPos.betweenClosed(-8, 199, -8, 8, 212, 8)) if ((p.getX() == -8 || p.getX() == 8 || p.getZ() == -8 || p.getZ() == 8 || p.getY() == 199 || p.getY() == 212) && sp().level().getBlockState(p).isAir()) n++; return n; }
    static void blast(String n, String setup, Runnable trigger) { cmd("fill -8 199 -8 8 212 8 deeperslate:deeperslate hollow"); cmd("fill -7 200 -7 7 211 7 air"); cmd("kill @e[type=item]"); cmd("fill -3 200 -3 3 201 3 deeperslate:cave_gas"); if (setup != null) cmd(setup); server(trigger); pause(25); sync(() -> log("BLAST by " + n + ": gas left " + gasLeft() + " blocks broken " + broken())); }
    static void walk(String n, String boots) { cmd("gamemode creative"); cmd("fill -7 199 -7 7 199 7 deeperslate:deeperslate"); cmd("fill -3 199 -3 3 199 3 deeperslate:thin_ice"); cmd("fill -4 190 -4 4 198 4 deeperslate:deeperslate hollow"); cmd("fill -3 191 -3 3 198 3 air"); cmd("setblock 0 191 0 deeperslate:deeperslate_spike"); cmd("clear @s"); if (boots != null) cmd("item replace entity @s armor.feet with " + boots); heal(); cmd("gamemode survival"); server(() -> sp().teleportTo(0.5, 200.0, 0.5)); int[] when = {-1}; long[] start = {0}; server(() -> start[0] = sp().level().getGameTime()); for (int i = 0; i < 50; i++) { pause(0); server(() -> {}); } sync(() -> { int ice = 0; for (BlockPos p : BlockPos.betweenClosed(-3, 199, -3, 3, 199, 3)) if (sp().level().getBlockState(p).is(DS("thin_ice"))) ice++; log("ICE " + n + ": ice left " + ice + ", broke after " + broke + " ticks"); }); state("  after the fall"); }
    static long placedAt; static int broke;
    @SubscribeEvent public static void iceWatch(TickEvent.LevelTickEvent e) { if (e.phase != TickEvent.Phase.END || !(e.level instanceof net.minecraft.server.level.ServerLevel l) || l.dimension() != Level.OVERWORLD || l.players().isEmpty()) return; var p = l.players().get(0); boolean ice = l.getBlockState(new BlockPos(0, 199, 0)).is(DS("thin_ice")); if (ice && p.isCreative()) { placedAt = -1; broke = -1; } else if (ice && placedAt < 0 && p.getX() > 0 && p.getX() < 1) placedAt = l.getGameTime(); else if (!ice && placedAt > 0 && broke < 0) broke = (int) (l.getGameTime() - placedAt); }
    static void show(String n) { run(() -> mc.options.hideGui = false); pause(6); shot(n); }
    static void mindState(String n) { sync(() -> log(n + ": fear " + (int) com.injuryadaptation.mind.Fear.of(data()) + " " + com.injuryadaptation.mind.Fear.stage(data()) + " bpm " + data().getBPM() + " adrenaline " + (int) data().getAdrenaline() + " conscious " + (int) data().getContiousness() + " brain " + (int) data().getBrainHealth() + " limp " + limp() + " speed " + sp().hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED))); }
    static void fearTo(float f) { server(() -> ((com.injuryadaptation.mind.Mind) data()).injuryAdaptation$setFear(f)); }
    static String limbs() { StringBuilder b = new StringBuilder(); for (Limb l : Limb.values()) if (data().getLimbMuscleHealth(l) < 99.5 || data().getLimbSkinHealth(l) < 99.5) b.append(" ").append(l).append(" ").append((int) data().getLimbMuscleHealth(l)).append("/").append((int) data().getLimbSkinHealth(l)); return b.toString(); }
    static void drop(int h, String helmet) { cmd("gamemode creative"); cmd("tp @s 0.5 200 0.5"); pause(30); heal(); cmd("clear @s"); if (helmet != null) cmd("item replace entity @s armor.head with " + helmet); server(() -> { data().setAdrenaline(0); sp().teleportTo(0.5, 200 + h, 0.5); }); cmd("gamemode survival"); pause(75); sync(() -> log("FALL " + h + " " + (helmet == null ? "bare" : helmet) + ": brain " + (int) data().getBrainHealth() + " conscious " + (int) data().getContiousness() + " health " + sp().getHealth() + " y " + (int) sp().getY() + " limp " + limp() + " limbs" + limbs())); }
    static net.minecraft.client.KeyMapping key(String... names) { for (var k : mc.options.keyMappings) for (String n : names) if (k.getName().equals(n)) return k; return null; }
    static void hold(net.minecraft.client.KeyMapping k, boolean down) { run(() -> { if (k != null) k.setDown(down); }); }
    static void holdLate(boolean down, String... names) { run(() -> { var k = key(names); if (k != null) { k.setDown(down); try { net.minecraft.client.KeyMapping.set(k.getKey(), down); } catch (Exception e) {} } else log("no key " + names[0]); }); }
    static com.injuryadaptation.rope.RopeEntity rope() { for (var r : com.injuryadaptation.rope.Ropes.in(sp().level())) return r; return null; }
    static com.injuryadaptation.rope.RopeEntity ropeC() { for (var r : com.injuryadaptation.rope.Ropes.in(mc.level)) return r; return null; }
    static int uses() { return sp().getMainHandItem().getDamageValue(); }
    static void use(float yaw, float pitch) { run(() -> { mc.player.setYRot(yaw); mc.player.setXRot(pitch); }); pause(4); run(() -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); pause(3); }
    static void ropeState(String n) { sync(() -> { var r = rope(); log(n + ": ropes " + com.injuryadaptation.rope.Ropes.in(sp().level()).size() + (r == null ? "" : " length " + r.length() + " at " + r.position()) + " used " + uses() + " y " + String.format("%.2f", sp().getY()) + " holding " + com.injuryadaptation.rope.Ropes.isHolding(sp()) + " client " + com.injuryadaptation.client.RopeClimbing.isClimbing() + " limp " + limp()); }); }
    static void face(float yaw, float pitch) { run(() -> { mc.player.setYRot(yaw); mc.player.setXRot(pitch); mc.player.yHeadRot = mc.player.yBodyRot = yaw; }); }
    static void vitals(float brain, float oxygen, float blood) { server(() -> { data().setContiousness(0); data().setBrainHealth(brain); data().setOxygen(oxygen); data().setBloodVolume(blood); }); }
    static void beats(String n) { StringBuilder b = new StringBuilder(); for (int k = 0; k < 20; k++) { pause(4); run(() -> b.append(Heartbeat.PULSE.beats()).append(' ')); } run(() -> log(n + " beats " + b)); }
    static float fib() { return com.injuryadaptation.heart.Heart.fibrillation(data()); }
    static void hs(String n) { sync(() -> log(String.format("%s: t %d fib %.3f %s bpm %.0f blood %.2f o2 %.0f conscious %.0f brain %.1f alive %s charges %d", n, sp().level().getGameTime(), fib(), com.injuryadaptation.heart.Heart.stage(data()), data().getBPM(), data().getBloodVolume(), data().getOxygen(), data().getContiousness(), data().getBrainHealth(), sp().isAlive(), com.injuryadaptation.heart.DefibrillatorItem.charges(sp().getMainHandItem())))); }
    static DefibrillatorScreen ds() { return (DefibrillatorScreen) mc.screen; }
    static void drag(int index, int side) { run(() -> ds().mouseClicked(ds().padX(index), ds().padY(index), 0)); pause(3); run(() -> ds().mouseDragged(mc.screen.width / 2 + side * ds().chestHalf() * .5, mc.screen.height / 2 - 14 + side * 14, 0, 0, 0)); pause(3); if (index == 0) shot("defib_drag"); run(() -> ds().mouseReleased(mc.screen.width / 2 + side * ds().chestHalf() * .5, mc.screen.height / 2 - 14 + side * 14, 0)); pause(3); }
    static void press() { run(() -> ds().mouseClicked(ds().buttonX(), ds().buttonY(), 0)); }
    static void blood(float v) { server(() -> data().setBloodVolume(v)); }
    static void minigame(String n) { run(() -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); pause(6); run(() -> log(n + " screen " + mc.screen.getClass().getSimpleName())); shot(n + "_open"); drag(0, 1); drag(0, -1); drag(1, 1); pause(20); shot(n + "_analyzing"); press(); pause(60); shot(n + "_ready"); press(); pause(60); shot(n + "_charging"); hs(n + " charging"); for (int k = 0; k < 14; k++) { pause(4); int kk = k; run(() -> { if (kk == 13) log("waited"); }); } pause(20); shot(n + "_after"); hs(n + " after"); run(() -> mc.screen.onClose()); pause(3); run(() -> mc.setScreen(null)); }
    static void moodles() {
        cmd("gamemode creative"); go(0, 200, 0, 3); pause(80); cmd("time set noon"); cmd("fill -10 199 -10 10 199 10 stone"); cmd("tp @s 0.5 200 0.5 0 0"); pause(40); heal(); cmd("gamemode survival"); cmd("gamerule lastStandChance 0"); pause(20);
        float[] f = {.1F, .3F, .6F, .9F, 1}; for (int k = 0; k < 5; k++) { float v = f[k]; for (int n = 0; n < 3; n++) { server(() -> { data().setBloodVolume(2.95F); data().setOxygen(100); com.injuryadaptation.heart.Heart.setFibrillation(data(), v); }); fearTo(97); pause(3); } shot("mood_" + k); }
        heal(); pause(30); fearTo(97); pause(4); shot("mood_5"); fearTo(97); pause(5); shot("mood_6"); fearTo(97); pause(5); shot("mood_7");
    }
    static void temp(float t) { server(() -> data().setTemperature(t)); }
    static void ledgeState(String n) { run(() -> log(String.format("%s: %.2f %.2f %.2f hanging %s server %s fall %.1f ground %s", n, mc.player.getX(), mc.player.getY(), mc.player.getZ(), LedgeHanging.isHanging(), com.injuryadaptation.rope.Ledges.isHanging(sp()), sp().fallDistance, mc.player.onGround()))); }
    static void ledges() {
        cmd("gamemode creative"); go(0, 200, 0, 3); pause(80); cmd("time set noon"); cmd("fill -10 199 -10 10 199 10 stone"); cmd("fill -4 200 4 4 202 8 stone"); cmd("clear @s"); cmd("gamerule lastStandChance 0"); cmd("tp @s 0.5 200 3.5 0 0"); pause(40); heal(); run(() -> { mc.player.getAbilities().flying = false; }); cmd("gamemode survival"); face(0, 0); pause(20);
        hold(mc.options.keyUse, true); hold(mc.options.keyJump, true); pause(2); hold(mc.options.keyJump, false); pause(20); ledgeState("jumped at a 3 high wall"); run(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)); pause(6); shot("ledge_hang"); run(() -> mc.options.setCameraType(CameraType.FIRST_PERSON)); hold(mc.options.keyLeft, true); pause(20); hold(mc.options.keyLeft, false); ledgeState("left"); hold(mc.options.keyRight, true); pause(90); ledgeState("right to the end"); hold(mc.options.keyRight, false); face(90, 0); pause(4); ledgeState("looking aside"); face(0, 0); cmd("tp @s 0.5 201.25 3.65 0 0"); pause(10); ledgeState("back in the middle");
        StringBuilder tr = new StringBuilder(); hold(mc.options.keyJump, true); for (int k = 0; k < 14; k++) { pause(1); run(() -> tr.append(String.format(" %.2f/%.2f", mc.player.getY(), mc.player.getZ()))); } hold(mc.options.keyJump, false); hold(mc.options.keyUse, false); pause(15); run(() -> log("vault" + tr)); ledgeState("over");
        cmd("tp @s 0.5 214 3.6 0 0"); pause(1); hold(mc.options.keyUse, true); pause(30); ledgeState("fell from 14 up, holding"); hold(mc.options.keyUse, false); pause(20); ledgeState("dropped"); sync(() -> log("limbs" + limbs())); heal();
        cmd("tp @s 0.5 200 3.5 0 0"); hold(mc.options.keyUse, true); hold(mc.options.keyJump, true); pause(2); hold(mc.options.keyJump, false); pause(15); ledgeState("again"); face(180, 0); pause(3); hold(mc.options.keyJump, true); pause(4); hold(mc.options.keyJump, false); hold(mc.options.keyUse, false); pause(20); ledgeState("jumped away");
        cmd("give @s injury_adaptation:climbing_rope"); cmd("setblock 0 206 0 stone"); cmd("tp @s 0.5 200 0.5"); pause(10); use(0, -89); pause(30); cmd("clear @s"); cmd("tp @s 0.5 200 -1 0 -10"); pause(10); shot("rope_near"); run(() -> { var r = ropeC(); if (r != null) { var e = r.body.along(1.45F + Math.max(0, (float) (r.getY() - 200 - 3.2))); log("rope " + r.position() + " length " + r.length()); } }); run(() -> { KeyMapping.click(mc.options.keyUse.getKey()); }); pause(6); run(() -> log("use on rope, standing: climbing " + RopeClimbing.isClimbing() + " y " + mc.player.getY())); hold(mc.options.keyUp, true); pause(20); hold(mc.options.keyUp, false); run(() -> log("climbed " + RopeClimbing.isClimbing() + " y " + mc.player.getY()));
        cmd("kill @e[type=injury_adaptation:hanging_rope]"); cmd("fill 6 200 4 10 209 8 stone"); cmd("give @s injury_adaptation:climbing_rope"); cmd("tp @s 7.5 210 4.4 180 40"); pause(20); hold(mc.options.keyShift, true); pause(6); run(() -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); pause(10); hold(mc.options.keyShift, false); cmd("clear @s"); cmd("tp @s 7.5 210 5.2 180 75"); pause(30); run(() -> { KeyMapping.click(mc.options.keyUse.getKey()); }); pause(20); run(() -> log("from above: ropes " + Ropes.in(mc.level).size() + " climbing " + RopeClimbing.isClimbing() + " at " + mc.player.position())); shot("rope_above"); hold(mc.options.keyDown, true); pause(40); hold(mc.options.keyDown, false); run(() -> log("down " + mc.player.position() + " limp " + limp()));
    }
    static void climate() {
        heal(); cmd("gamemode survival"); cmd("tp @s 0.5 200 0.5"); pause(10); server(() -> { for (Limb l : Limb.values()) Wounds.addFrostbite(data(), l, l == Limb.HEAD ? 60 : l == Limb.CHEST ? 90 : 25); data().setLimbBleedRate(Limb.CHEST, .1F / 1200); data().setLimbInfection(Limb.HEAD, 60); data().setLimbDesinfected(Limb.LEFT_ARM, 100); data().setLimbInfection(Limb.LEFT_LEG, 60); }); pause(5);
        run(() -> mc.setScreen(new net.adinvas.prototype_pain.client.gui.HealthScreen(mc.player.getUUID()))); pause(12); shot("menu_1"); pause(6); shot("menu_2"); run(() -> mc.screen.onClose()); heal(); pause(5);
        for (float t : new float[] {33, 31, 29, 27.6F}) { for (int k = 0; k < 5; k++) { temp(t); pause(5); } hs("at " + t); if (t == 29) shot("cold"); } for (int k = 0; k < 6; k++) { temp(26.8F); pause(5); } hs("at 26.8"); heal(); pause(10);
        for (int k = 0; k < 40; k++) { temp(41.8F); pause(5); } hs("hot"); shot("hot"); for (int k = 0; k < 40; k++) { temp(39.5F); pause(5); } hs("cooler"); for (int k = 0; k < 60; k++) { temp(38); pause(5); } hs("cool"); heal();
        server(() -> { data().setBloodVolume(3.2F); data().setTemperature(33); data().setOxygen(50); for (Limb l : Limb.values()) data().setLimbPain(l, 60); }); fearTo(97); pause(6); shot("left_1"); fearTo(97); pause(7); shot("left_2"); run(() -> com.injuryadaptation.client.sound.SoundConfig.MOODLES_LEFT.set(false)); fearTo(97); pause(4); shot("bottom"); run(() -> com.injuryadaptation.client.sound.SoundConfig.MOODLES_LEFT.set(true)); run(() -> mc.setScreen(new OptionsScreen(null))); pause(5); shot("options"); run(() -> mc.screen.onClose()); for (int k = 0; k < 5; k++) { vitals(80, 100, 5); pause(8); } shot("out"); heal(); pause(30);
    }
    static void heart() {
        cmd("gamemode creative"); go(0, 200, 0, 3); pause(80); cmd("time set noon"); cmd("fill -10 199 -10 10 199 10 stone"); cmd("tp @s 0.5 200 0.5 0 0"); pause(40); heal(); cmd("gamemode survival"); cmd("gamerule lastStandChance 0"); cmd("clear @s"); cmd("give @s injury_adaptation:defibrillator"); cmd("give @s redstone 5"); pause(20);
        sync(() -> log("recipe " + sp().getServer().getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("injury_adaptation:defibrillator")).isPresent())); run(() -> mc.setScreen(new net.adinvas.prototype_pain.client.gui.HealthScreen(mc.player.getUUID()))); pause(10); shot("menu_ok"); run(() -> mc.screen.onClose());
        blood(2.95F); pause(20); hs("start"); for (int k = 0; k < 3; k++) { pause(200); blood(2.95F); hs("  "); shot("fib_" + k); } run(() -> mc.setScreen(new net.adinvas.prototype_pain.client.gui.HealthScreen(mc.player.getUUID()))); pause(10); shot("menu_bad"); run(() -> mc.screen.onClose()); pause(4);
        minigame("low"); blood(4.5F); server(() -> com.injuryadaptation.heart.Heart.setFibrillation(data(), .6F)); pause(10); minigame("good"); pause(20); hs("later");
        blood(2.95F); server(() -> com.injuryadaptation.heart.Heart.setFibrillation(data(), .86F)); for (int k = 0; k < 6; k++) { pause(30); hs(" late"); if (k == 1) shot("fib_late"); if (k == 4) shot("fib_flat"); } hs("flat"); sync(() -> { com.injuryadaptation.heart.Heart.compress(sp(), sp(), net.adinvas.prototype_pain.network.CPRPacket.Success.HIGH); log("after one compression " + fib()); for (int k = 0; k < 40; k++) com.injuryadaptation.heart.Heart.compress(sp(), sp(), net.adinvas.prototype_pain.network.CPRPacket.Success.HIGH); log("after 41 " + fib()); data().setBloodVolume(4.5F); for (int k = 0; k < 40; k++) com.injuryadaptation.heart.Heart.compress(sp(), sp(), net.adinvas.prototype_pain.network.CPRPacket.Success.HIGH); log("with blood " + fib()); });
        heal(); pause(20); server(() -> sp().getMainHandItem().setDamageValue(8)); pause(5); run(() -> mc.options.keyShift.setDown(true)); pause(5); run(() -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); pause(5); run(() -> mc.options.keyShift.setDown(false)); hs("recharged with 5 redstone");
        blood(2.95F); server(() -> com.injuryadaptation.heart.Heart.setFibrillation(data(), .999F)); for (int k = 0; k < 9; k++) { pause(200); hs(" stopped"); }
    }
    static void monitor() {
        cmd("gamemode creative"); go(0, 200, 0, 3); pause(80); cmd("time set noon"); cmd("fill -10 199 -10 10 199 10 stone"); cmd("gamerule doImmediateRespawn false"); cmd("tp @s 0.5 200 0.5 0 0"); pause(40); heal(); cmd("gamemode survival"); cmd("gamerule lastStandChance 0"); pause(20);
        for (int k = 0; k < 10; k++) { vitals(80, 100, 5); pause(8); } shot("mon_1"); vitals(80, 100, 5); beats("80%"); shot("mon_2");
        for (int k = 0; k < 8; k++) { vitals(26, 60, 5); pause(5); } shot("mon_3"); for (int k = 0; k < 3; k++) { vitals(14, 0, 5); pause(8); } run(() -> log("brain " + cdata().getBrainHealth() + " oxygen " + cdata().getOxygen())); shot("mon_4"); run(() -> log("arrest " + Heartbeat.PULSE.beats())); for (int k = 0; k < 14; k++) { vitals(14, 0, 5); pause(5); } run(() -> log("still " + Heartbeat.PULSE.beats())); shot("mon_5"); vitals(0, 0, 5); pause(25); run(() -> log("alive " + mc.player.isAlive() + " screen " + mc.screen)); shot("mon_6"); pause(140); shot("mon_7");
        run(() -> { mc.player.respawn(); mc.setScreen(null); }); pause(60); run(() -> log("respawned " + mc.player.isAlive())); heal(); pause(20); shot("mon_8");
    }
    static void ropes() {
        cmd("time set noon"); cmd("weather clear"); cmd("gamemode creative"); cmd("tp @s 0.5 200 0.5"); go(0, 200, 0, 3); cmd("fill -10 199 -10 10 199 10 stone"); cmd("kill @e[type=injury_adaptation:hanging_rope]"); cmd("fill -3 212 3 3 212 6 stone"); cmd("clear @s"); cmd("give @s injury_adaptation:climbing_rope"); heal(); cmd("gamemode survival"); cmd("tp @s 0.5 200 0.5"); pause(40);
        use(0, -72); pause(30); ropeState("THROWN at ceiling 12 up"); pause(20); run(() -> { double least = 9e9, most = -9e9; var b = ropeC(); if (b != null) log("client rope points " + b.body.points() + " end " + b.body.at(b.body.points() - 1, 1)); });
        run(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)); cmd("tp @s 0.5 200 -1.5 0 -15"); pause(20); shot("rope_hang");
        server(() -> { var r = rope(); if (r != null) sp().teleportTo(r.getX(), 200.6, r.getZ()); }); pause(6); ropeState("GRABBED"); hold(mc.options.keyUp, true); for (int k = 0; k < 4; k++) { pause(12); ropeState(" climbing"); if (k == 1) shot("rope_climb"); } hold(mc.options.keyUp, false); pause(30); ropeState("HANGING still"); hold(mc.options.keyLeft, true); pause(14); hold(mc.options.keyLeft, false); hold(mc.options.keyRight, true); pause(14); hold(mc.options.keyRight, false); shot("rope_swing");
        int[] n = {0}; for (int k = 0; k < 30; k++) { server(() -> { if (com.injuryadaptation.rope.Ropes.isHolding(sp())) { n[0]++; sp().invulnerableTime = 0; sp().hurt(sp().damageSources().mobAttack(EntityType.ZOMBIE.create(sp().level())), 4); } }); pause(4); } pause(6); ropeState("HIT until off"); shot("rope_off"); sync(() -> log("hits before falling " + n[0])); pause(80); heal();
        // miss, extend, ledge
        cmd("gamemode survival"); cmd("tp @s 0.5 200 -6"); pause(20); use(180, -60); pause(70); ropeState("MISSED into the sky"); 
        cmd("kill @e[type=injury_adaptation:hanging_rope]"); cmd("fill 20 200 0 26 240 6 stone"); cmd("fill 12 180 0 19 199 6 air"); cmd("tp @s 20.5 241 3.5"); pause(40); face(90, 30); pause(4); hold(mc.options.keyShift, true); pause(6); run(() -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); pause(10); hold(mc.options.keyShift, false); pause(20); ropeState("LET DOWN over the edge");
        server(() -> { var r = rope(); if (r != null) sp().teleportTo(r.getX() - .1, 235, r.getZ()); }); pause(6); ropeState("caught it"); run(() -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); pause(14); ropeState("EXTENDED"); run(() -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); pause(14); ropeState("EXTENDED again"); hold(mc.options.keyDown, true); pause(60); hold(mc.options.keyDown, false); ropeState("went down"); cmd("tp @s 6 214 3.5 -90 -20"); cmd("gamemode creative"); run(() -> { mc.player.getAbilities().flying = true; mc.options.setCameraType(CameraType.FIRST_PERSON); }); pause(60); shot("rope_long"); run(() -> { var b = ropeC(); double a = 0; if (b != null) { var e = b.body.at(b.body.points() - 1, 1); log("sway of the end " + Math.hypot(e.x - b.getX(), e.z - b.getZ()) + " length " + b.body.length()); } });
        run(() -> mc.player.getAbilities().flying = false); cmd("gamemode survival"); server(() -> { var r = rope(); if (r != null) sp().teleportTo(r.getX() - .3, 237, r.getZ()); }); face(-90, 0); pause(12); ropeState("before the top"); hold(mc.options.keyUp, true); StringBuilder tr = new StringBuilder(); for (int k = 0; k < 60; k++) { pause(1); run(() -> { if (mc.player.getX() > 21) mc.options.keyUp.setDown(false); tr.append(String.format(" %.1f,%.1f%s", mc.player.getX(), mc.player.getY(), com.injuryadaptation.client.RopeClimbing.isClimbing() ? "R" : "")); }); } hold(mc.options.keyUp, false); run(() -> log("path" + tr)); pause(10); ropeState("CLIMBED over the top"); sync(() -> log("on ground " + sp().onGround() + " at " + sp().position()));
        face(90, 40); pause(2); server(() -> { var r = rope(); if (r != null) sp().level().setBlockAndUpdate(new BlockPos(20, 240, 3), Blocks.AIR.defaultBlockState()); }); pause(30); ropeState("BLOCK mined away");
    }
    static void looks() {
        cmd("gamemode creative"); cmd("tp @s 0.5 200 0.5 180 0"); go(0, 200, 0, 3); pause(80); cmd("time set noon"); cmd("weather clear"); cmd("fill -10 199 -10 10 199 10 stone"); cmd("clear @s"); cmd("tp @s 0.5 200 0.5 180 0"); pause(60); run(() -> mc.player.getAbilities().flying = false); heal(); run(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)); cmd("gamemode survival"); pause(20); shot("look_0");
        server(() -> { data().setLimbSkinHealth(Limb.LEFT_ARM, 45); data().setLimbSkinHealth(Limb.CHEST, 70); data().setLimbMuscleHealth(Limb.RIGHT_LEG, 30); data().setLimbBleedRate(Limb.LEFT_ARM, 0.9F / 1200); data().setLimbBleedRate(Limb.HEAD, 0.3F / 1200); data().setLimbSkinHealth(Limb.HEAD, 60); Wounds.addBurn(data(), Limb.RIGHT_ARM, 50); Wounds.addFrostbite(data(), Limb.LEFT_FOOT, 80); }); for (int k = 0; k < 10; k++) { server(() -> data().setLimbBleedRate(Limb.LEFT_ARM, 0.9F / 1200)); pause(7); } server(() -> data().setBloodVolume(5)); pause(6); run(() -> mc.options.fov().set(50)); pause(4); server(() -> data().setLimbBleedRate(Limb.LEFT_ARM, 0.9F / 1200)); shot("look_1"); sync(() -> log("bleeding " + data().getCombinedBleed() * 1200 + " L/min blood " + data().getBloodVolume()));
        server(() -> { ((net.adinvas.prototype_pain.item.IMedicalMinigameUsable) net.adinvas.prototype_pain.item.ModItems.Dressing.get()).useMinigameAction(10, sp(), Limb.LEFT_ARM); ((net.adinvas.prototype_pain.item.IMedicalMinigameUsable) net.adinvas.prototype_pain.item.ModItems.Dressing.get()).useMinigameAction(10, sp(), Limb.HEAD); ((net.adinvas.prototype_pain.item.IMedicalMinigameUsable) net.adinvas.prototype_pain.item.ModItems.OldRag.get()).useMinigameAction(10, sp(), Limb.CHEST); }); server(() -> { data().setLimbBleedRate(Limb.LEFT_ARM, 0); data().setBloodVolume(5); data().setOxygen(100); }); pause(20); shot("look_2"); run(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK)); pause(6); shot("look_3"); run(() -> mc.options.setCameraType(CameraType.FIRST_PERSON)); run(() -> mc.options.fov().set(70)); pause(10); shot("look_hand");
        run(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)); server(() -> { data().setLimbBleedRate(Limb.HEAD, 0); data().setBloodVolume(5); }); for (int k = 0; k < 1; k++) { server(() -> { data().setBloodVolume(3.2F); data().setTemperature(31); data().setOxygen(50); for (Limb l : Limb.values()) data().setLimbPain(l, 60); }); fearTo(97); pause(6); shot("moodle_" + k); } heal(); fearTo(0); pause(20);
        run(() -> mc.setScreen(new com.injuryadaptation.client.face.FacesScreen(null))); pause(8); shot("faces_1"); run(() -> { double x = mc.screen.width / 2.0 - 158, y = Math.max(44, mc.screen.height / 2.0 - 72); mc.screen.mouseClicked(mc.screen.width / 2.0 - 158 + 140 + 12 * 14 - 160, y + 20, 0); for (int k = 0; k < 6; k++) mc.screen.mouseClicked(x + 24 + k * 16, y + 8, 0); }); pause(6); shot("faces_2"); run(() -> mc.screen.onClose()); pause(6); run(() -> log("own face saved " + java.nio.file.Files.exists(java.nio.file.Path.of("config/injury_adaptation/faces/scared.png")) + " in use " + (com.injuryadaptation.client.face.FearFaces.custom(com.injuryadaptation.mind.Fear.Stage.SCARED) != null)));
        for (int k = 0; k < 4; k++) { fearTo(55); pause(6); } shot("face_own"); fearTo(0);
    }
    static String acts() { try { Class<?> c; try { c = Class.forName("com.alrex.parcool.common.Parkourability"); } catch (ClassNotFoundException e) { c = Class.forName("com.alrex.parcool.common.capability.Parkourability"); } Object p = c.getMethod("get", net.minecraft.world.entity.player.Player.class).invoke(null, mc.player); Object l; try { l = c.getMethod("getActions").invoke(p); } catch (NoSuchMethodException e) { l = c.getMethod("getList").invoke(p); } StringBuilder b = new StringBuilder(); for (Object a : (Iterable<?>) l) try { if ((boolean) a.getClass().getMethod("isDoing").invoke(a)) b.append(a.getClass().getSimpleName()).append(' '); } catch (NoSuchMethodException e) {} return b.toString(); } catch (Exception e) { return "ERR " + e; } }
    static final Set<String> SEEN = new TreeSet<>();
    static StringBuilder trace; @SubscribeEvent public static void traced(TickEvent.PlayerTickEvent e) { if (trace != null && e.phase == TickEvent.Phase.END && e.player instanceof net.minecraft.server.level.ServerPlayer p) trace.append(String.format(" %.1f%s", p.getY(), limp() ? "L" : "")); }
    @SubscribeEvent public static void seeActs(TickEvent.ClientTickEvent e) { if (e.phase == TickEvent.Phase.END && mc.screen != null && mc.screen.getClass().getName().contains("parcool")) mc.setScreen(null); if (e.phase == TickEvent.Phase.END && System.getenv("PARCOOL") != null && mc.player != null && mc.level != null) for (String a : acts().split(" ")) if (!a.isEmpty()) SEEN.add(a); }
    static void parcool() {
        cmd("parcool action unlock @s all"); cmd("parcool action unlock all"); pause(10);
        run(() -> { var b = new StringBuilder(); for (var k : mc.options.keyMappings) if (k.getName().contains("parcool")) b.append(k.getName()).append('=').append(k.getKey().getName()).append(' '); log("PARCOOL keys " + b); });
        cmd("gamemode creative"); go(0, 200, 0, 3); pause(60); cmd("fill -10 199 -10 10 199 10 stone"); cmd("fill -10 200 -10 10 206 10 air"); cmd("fill -3 200 3 3 200 3 stone"); cmd("fill -3 200 8 3 202 8 stone"); cmd("tp @s 0.5 200 -8 0 0"); heal(); cmd("gamemode survival"); pause(30);
        face(0, 0); hold(mc.options.keySprint, true); holdLate(true, "key.parcool.FastRun", "key.parcool.fast_move"); hold(mc.options.keyUp, true); holdLate(true, "key.parcool.Vault"); pause(45); holdLate(false, "key.parcool.Vault"); holdLate(true, "key.parcool.ClingToCliff", "key.parcool.hang"); hold(mc.options.keyJump, true); pause(12); hold(mc.options.keyJump, false); pause(40); shot("parcool_wall"); hold(mc.options.keyJump, true); pause(10); hold(mc.options.keyJump, false); holdLate(false, "key.parcool.ClingToCliff", "key.parcool.hang"); hold(mc.options.keyUp, false); holdLate(false, "key.parcool.FastRun", "key.parcool.fast_move"); hold(mc.options.keySprint, false);
        run(() -> { log("PARCOOL moves seen " + SEEN); SEEN.clear(); });
        cmd("fill -10 200 -10 10 206 10 air"); cmd("fill -10 199 -10 10 199 10 stone");
        for (int h : new int[] {8, 12}) for (boolean roll : new boolean[] {false, true}) { cmd("gamemode creative"); cmd("tp @s 0.5 200 0.5 0 0"); pause(30); heal(); cmd("gamemode survival"); pause(20); if (roll) holdLate(true, "key.parcool.Breakfall", "key.parcool.breakfall"); pause(6); run(() -> SEEN.clear()); sync(() -> { data().setAdrenaline(0); trace = new StringBuilder(); sp().teleportTo(0.5, 200 + h, 0.5); }); pause(60); if (roll) holdLate(false, "key.parcool.Breakfall", "key.parcool.breakfall"); pause(10); sync(() -> { log("FALL " + h + " roll key " + roll + ": limbs" + limbs() + " moves " + SEEN + " trace" + (trace.length() > 420 ? trace.substring(0, 420) : trace)); trace = null; }); }
    }
    static BlockPos cave(boolean unstable) { var l = sp().serverLevel(); BlockPos o = sp().blockPosition(), best = null; int top = 0; for (int x = -56; x <= 56; x += 4) for (int z = -56; z <= 56; z += 4) for (int y = -480; y < -165; y += 4) { BlockPos p = new BlockPos(o.getX() + x, y, o.getZ() + z); if (!l.isEmptyBlock(p) || !l.isEmptyBlock(p.above()) || l.isEmptyBlock(p.below()) || com.deeperslate.world.Danger.isUnstable(l.getSeed(), p) != unstable) continue; int n = 0; for (int a = -6; a <= 6; a += 3) for (int b = -6; b <= 6; b += 3) if (l.isEmptyBlock(p.offset(a, 1, b))) n++; int h = 2; while (h < 40 && l.isEmptyBlock(p.above(h))) h++; if (h < 6 || h > 24) continue; if (n > top) { top = n; best = p; } } return best; }
    static void storm() {
        cmd("gamemode spectator"); cmd("gamerule doMobSpawning false"); go(0, -300, 0, 4); cmd("effect give @s minecraft:night_vision infinite 0 true");
        BlockPos[] at = new BlockPos[2]; sync(() -> { at[0] = cave(true); at[1] = cave(false); log("UNSTABLE spot " + at[0] + " stable spot " + at[1]); });
        sync(() -> { com.deeperslate.Config.EXPLOSION_CHANCE.set(1.0); if (at[1] != null) { sp().teleportTo(at[1].getX() + .5, at[1].getY(), at[1].getZ() + .5); var t = new net.minecraft.world.entity.item.PrimedTnt(sp().level(), at[1].getX() + .5, at[1].getY() + 1, at[1].getZ() + .5, null); t.setFuse(5); sp().level().addFreshEntity(t); } }); pause(30); sync(() -> log("TNT in stable cave starts one: " + com.deeperslate.hazard.CaveIns.isNear(sp().serverLevel(), sp().blockPosition())));
        cmd("gamemode creative"); sync(() -> { sp().teleportTo(at[0].getX() + .5, at[0].getY(), at[0].getZ() + .5); var t = new net.minecraft.world.entity.item.PrimedTnt(sp().level(), at[0].getX() + 5, at[0].getY() + 1, at[0].getZ() + .5, null); t.setFuse(5); sp().level().addFreshEntity(t); }); pause(12); long[] t0 = {0}; int[] first = {-1}; sync(() -> { t0[0] = sp().level().getGameTime(); log("TNT in unstable cave starts one: " + com.deeperslate.hazard.CaveIns.isNear(sp().serverLevel(), sp().blockPosition()) + ", default chance " + com.deeperslate.Config.EXPLOSION_CHANCE.getDefault()); });
        for (int k = 0; k < 24; k++) { pause(34); server(() -> { if (rocks() > 0 && first[0] < 0) { first[0] = (int) (sp().level().getGameTime() - t0[0]); log("ROCKS begin after " + first[0] / 20 + " s"); } }); }
        sync(() -> log("CAVE-IN over, rocks left " + rocks() + " near " + com.deeperslate.hazard.CaveIns.isNear(sp().serverLevel(), sp().blockPosition())));
        cmd("gamemode survival"); heal(); sync(() -> { data().setTemperature(36.6F); log("BLIZZARD " + com.deeperslate.hazard.Blizzards.start(sp().serverLevel())); });
        for (int k = 1; k <= 14; k++) { pause(170); int q = k; sync(() -> { data().setOxygen(100); int snow = 0, spikes = 0; for (BlockPos p : BlockPos.betweenClosed(sp().blockPosition().offset(-12, -6, -12), sp().blockPosition().offset(12, 14, 12))) { var b = sp().level().getBlockState(p); if (b.is(Blocks.SNOW)) snow += b.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS); if (b.is(DS("deeperslate_spike"))) spikes++; } log("STORM " + sp().level().getGameTime() % 100000 + " strength " + com.deeperslate.hazard.Blizzards.strength(sp().serverLevel()) + " on you " + com.deeperslate.world.Depths.storm(sp()) + " body " + data().getTemperature() + " snow layers " + snow + " spikes " + spikes + " fear " + (int) com.injuryadaptation.mind.Fear.of(data()) + " alive " + sp().isAlive()); }); if (k == 5 || k == 8 || k == 11) shot("storm_" + k); }
    }
    static void deep() {
        run(() -> { mc.getWindow().setWindowed(960, 540); mc.options.renderDistance().set(5); mc.options.hideGui = false; });
        if (System.getenv("PARCOOL") != null) parcool(); if (MODE.equals("all")) { ledges(); climate(); heart(); }
    }
    static void loadLoad() {}
    static net.minecraft.world.entity.decoration.ArmorStand cam;
    static void camera() { run(() -> { double a = Math.toRadians(baseYaw); double x = spot[0].getX() + .5 + Math.sin(a) * 4.6, z = spot[0].getZ() + .5 - Math.cos(a) * 4.6; cam = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, x, spot[0].getY() + 1.1, z); cam.xo = cam.xOld = x; cam.yo = cam.yOld = cam.getY(); cam.zo = cam.zOld = z; mc.setCameraEntity(cam); }); }
    static void stand() { server(() -> sp().connection.teleport(spot[0].getX() + .5, spot[0].getY(), spot[0].getZ() + .5, baseYaw, 0)); }
    static boolean floor(BlockPos f, double a, double k) { double r = Math.toRadians(a); BlockPos p = BlockPos.containing(f.getX() + .5 - Math.sin(r) * k, f.getY() + 1, f.getZ() + .5 + Math.cos(r) * k); int d = 0; while (d < 5 && sp().level().isEmptyBlock(p)) { p = p.below(); d++; } return d > 0 && d < 5; }
    static BlockPos tnt;
    static int roofAt(BlockPos p) { int h = 0; while (h < 40 && sp().level().getBlockState(p.above(h)).getCollisionShape(sp().level(), p.above(h)).isEmpty()) h++; return h; }
    static double sight(BlockPos s, double a, double up) { double r = Math.toRadians(a), d = 0; while (d < 30 && sp().level().isEmptyBlock(BlockPos.containing(s.getX() + .5 - Math.sin(r) * d, s.getY() + 1.6 + up * d, s.getZ() + .5 + Math.cos(r) * d))) d += .5; return d; }
    static BlockPos set() {
        BlockPos best = null; double top = 0; int ox = sp().getBlockX(), oz = sp().getBlockZ(); Level l = sp().level();
        for (int x = -70; x < 70; x += 4) for (int z = -70; z < 70; z += 4) for (int y = -242; y < -160; y += 3) { BlockPos f = new BlockPos(ox + x, y, oz + z); if (!l.isEmptyBlock(f)) continue; int d = 0; while (l.isEmptyBlock(f.below()) && d++ < 5) f = f.below(); if (d >= 5 || !l.isEmptyBlock(f.above())) continue; int h = roofAt(f); if (h < 8 || h > 16) continue;
            for (int a = 0; a < 360; a += 30) { double front = Math.min(sight(f, a, 0), 24), wide = Math.min(sight(f, a - 25, .1), 18) + Math.min(sight(f, a + 25, .1), 18), back = Math.min(sight(f, a + 180, .15), 5); if (back < 4.5 || front < 14) continue; if (sight(f, a + 180, .35) < 6) continue; int low = 0; boolean ok = true; for (int k = 2; k <= 14 && ok; k += 2) ok = floor(f, a, k); if (!ok) continue; for (int k = 4; k <= 12; k += 2) { if (floor(f, a - 28, k)) low++; if (floor(f, a + 28, k)) low++; } double r = Math.toRadians(a); for (int k = 3; k <= 15; k += 3) { int q = roofAt(BlockPos.containing(f.getX() - Math.sin(r) * k, f.getY() + 2, f.getZ() + Math.cos(r) * k)); if (q > 4 && q < 17) low++; } double v = front + wide + low * 9; if (v > top) { top = v; best = f; baseYaw = a; } } }
        log("SET " + best + " score " + top + " yaw " + baseYaw + " roof " + (best == null ? 0 : roofAt(best))); return best;
    }
    static final Map<String, Integer> totals = new TreeMap<>();
    static void plan() {
        run(() -> { mc.options.pauseOnLostFocus = false; mc.options.renderDistance().set(5); mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE; mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE); });
        cmd("gamerule doDaylightCycle false"); cmd("gamerule doMobSpawning false"); cmd("gamerule randomTickSpeed 0"); cmd("time set 6000"); pause(60);
        if (DEEP) deep(); else flat();
        run(() -> { log("DONE"); try { Files.writeString(Path.of("testdone"), "x"); } catch (Exception e) {} mc.stop(); });
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        try {
            if (cutting) cut();
            if (!made) {
                if (mc.screen == null || mc.getOverlay() != null || ++wait < 40) return;
                made = true; wait = 0;
                if (MODE.equals("upgrade")) { mc.createWorldOpenFlows().loadLevel(mc.screen, "devtest"); return; }
                mc.createWorldOpenFlows().createFreshLevel("devtest", new LevelSettings("devtest", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(1L, true, false),
                        r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(DEEP ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions());
                return;
            }
            if (made && mc.level == null && mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen c2) { log("CONFIRM " + c2.getTitle().getString()); for (var w : c2.children()) if (w instanceof net.minecraft.client.gui.components.Button bb) { bb.onPress(); break; } return; }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.getSingleplayerServer().getPlayerList().getPlayers().isEmpty()) return;
            if (!planned) { planned = true; plan(); wait = 60; }
            if (wait > 0) { wait--; return; }
            if (!steps.isEmpty()) steps.poll().run();
        } catch (Throwable t) { log("FAIL exception " + t); }
    }
}
