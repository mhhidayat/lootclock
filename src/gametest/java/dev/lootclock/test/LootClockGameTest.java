package dev.lootclock.test;

import java.util.UUID;

import dev.lootclock.LootClockClient;
import dev.lootclock.LootClockConfig.Mode;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;

public class LootClockGameTest implements FabricClientGameTest {
	private static final UUID ITEM = new UUID(0, 1);
	private static final int MISSING = Integer.MIN_VALUE;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(minecraft -> LootClockClient.CONFIG.mode = Mode.WARNING);
		singleplayerShowsRealAge(context);
		serverTimerSurvivesLeavingAndReturning(context);
	}

	private static void singleplayerShowsRealAge(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 25");

			summon(server, "~3 ~ ~5", 1000, "diamond", new UUID(0, 2));
			summon(server, "~1 ~ ~5", 5000, "golden_apple", ITEM);
			summon(server, "~-1 ~ ~5", 5700, "netherite_sword", new UUID(0, 3));
			summon(server, "~-3 ~ ~5", -32768, "elytra", new UUID(0, 4));
			for (int i = 0; i < 6; i++) summon(server, "~ ~ ~3", 2000 + i * 400, "bread", new UUID(1, i));

			context.waitTicks(50);
			assertClose("singleplayer age", serverAge(server), clientAge(context), 5);
			context.takeScreenshot("lootclock-warning");

			context.getInput().pressKey(LootClockClient.CYCLE_MODE);
			context.waitTicks(10);
			check(context.computeOnClient(minecraft -> LootClockClient.CONFIG.mode) == Mode.ALWAYS, "key should switch to ALWAYS");
			context.takeScreenshot("lootclock-always");

			context.getInput().pressKey(LootClockClient.CYCLE_MODE);
			context.waitTicks(10);
			context.takeScreenshot("lootclock-off");
			context.getInput().pressKey(LootClockClient.CYCLE_MODE);
			context.waitTicks(2);
			check(context.computeOnClient(minecraft -> LootClockClient.CONFIG.mode) == Mode.WARNING, "key should wrap to WARNING");
		}
	}

	/** Runs the multiplayer code path against an integrated server, which needs no EULA. */
	private static void serverTimerSurvivesLeavingAndReturning(ClientGameTestContext context) {
		context.runOnClient(minecraft -> LootClockClient.TRACKER.setTreatAsRemote(true));

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			setViewDistance(context, 5);
			world.getConnection().waitForChunksRender();
			server.runCommand("execute as @p at @s run tp @s 0 ~ 0 0 25");
			context.waitTicks(20);
			summon(server, "~ ~ ~4", 0, "diamond", ITEM);
			context.waitTicks(100);
			assertClose("fresh drop", serverAge(server), clientAge(context), 5);
			context.runOnClient(minecraft -> LootClockClient.CONFIG.mode = Mode.ALWAYS);
			context.waitTicks(5);
			context.takeScreenshot("lootclock-server");

			check(isLabelled(context), "visible item should have a label");
			server.runCommand("execute at @p run fill ~-3 ~ ~2 ~3 ~4 ~2 stone");
			context.waitTicks(15);
			check(!isLabelled(context), "item behind a wall should have no label");
			server.runCommand("execute at @p run fill ~-3 ~ ~2 ~3 ~4 ~2 air");

			// Within simulation distance but beyond view distance: the chunk unloads and the item stops ageing.
			int before = serverAge(server);
			leaveAndReturn(context, server, 130);
			check(serverAge(server) < before + 150, "item should have been frozen");
			assertClose("short trip, chunk unloaded", serverAge(server), clientAge(context), 40);

			before = serverAge(server);
			leaveAndReturn(context, server, 3000);
			check(serverAge(server) < before + 150, "item should have been frozen");
			assertClose("long trip, chunk unloaded", serverAge(server), clientAge(context), 40);

			// Out of tracking range, but the server keeps ticking the item.
			setViewDistance(context, 12);
			before = serverAge(server);
			leaveAndReturn(context, server, 130);
			check(serverAge(server) >= before + 200, "item should have kept ageing");
			assertClose("short trip, chunk ticking", serverAge(server), clientAge(context), 20);
		} finally {
			context.runOnClient(minecraft -> LootClockClient.TRACKER.setTreatAsRemote(false));
			setViewDistance(context, 5);
		}
	}

	private static void setViewDistance(ClientGameTestContext context, int chunks) {
		context.runOnClient(minecraft -> minecraft.options.renderDistance().set(chunks));
		context.waitTicks(40);
	}

	private static boolean isLabelled(ClientGameTestContext context) {
		return context.computeOnClient(minecraft -> minecraft.level.getEntity(ITEM) instanceof ItemEntity item
				&& LootClockClient.TRACKER.isLabelled(item));
	}

	private static void leaveAndReturn(ClientGameTestContext context, TestServerContext server, int distance) {
		server.runCommand("execute as @p at @s run tp @s " + distance + " ~ 0");
		context.waitFor(minecraft -> clientAge(minecraft.level.getEntity(ITEM)) == MISSING);
		context.waitTicks(200);
		server.runCommand("execute as @p at @s run tp @s 0 ~ 0");
		context.waitFor(minecraft -> clientAge(minecraft.level.getEntity(ITEM)) != MISSING);
		context.waitTicks(10);
	}

	private static void summon(TestServerContext server, String pos, int age, String item, UUID id) {
		int[] parts = {(int) (id.getMostSignificantBits() >> 32), (int) id.getMostSignificantBits(),
				(int) (id.getLeastSignificantBits() >> 32), (int) id.getLeastSignificantBits()};
		server.runCommand("execute at @p run summon item " + pos + " {Age:" + age + "s,PickupDelay:32767s,UUID:[I;"
				+ parts[0] + "," + parts[1] + "," + parts[2] + "," + parts[3]
				+ "],Item:{id:\"minecraft:" + item + "\",count:1}}");
	}

	private static int clientAge(net.minecraft.world.entity.Entity entity) {
		return entity instanceof ItemEntity item ? item.getAge() : MISSING;
	}

	private static int clientAge(ClientGameTestContext context) {
		return context.computeOnClient(minecraft -> clientAge(minecraft.level.getEntity(ITEM)));
	}

	private static int serverAge(TestServerContext server) {
		return server.computeOnServer((MinecraftServer s) -> clientAge(s.overworld().getEntity(ITEM)));
	}

	private static void assertClose(String what, int expected, int actual, int tolerance) {
		LootClockClient.LOGGER.info("[test] {}: server={} client={}", what, expected, actual);
		check(expected != MISSING && Math.abs(expected - actual) <= tolerance,
				what + ": server age " + expected + ", client age " + actual);
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
