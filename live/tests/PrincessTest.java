import java.util.*;
import megamek.client.bot.princess.*;
import megamek.common.board.*;
import megamek.common.enums.MoveStepType;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import megamek.common.moves.MovePath;

public final class PrincessTest {
    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        var bot = new LiveGateway.PracticePrincess(0, LiveGateway.STANDARD);
        try {
            var game = bot.getGame();
            game.setBoard(Board.createEmptyBoard(9, 9));
            var owner = new megamek.common.Player(0, "PRIVATE_NAME");
            game.addPlayer(0, owner);
            var unit = new megamek.common.loaders.MekFileParser(new java.io.File("data/mekfiles/unit_files.zip"),
                  "meks/3039u/Wolverine WVR-6R.mtf").getEntity();
            unit.setId(1);
            unit.setOwner(owner);
            game.addEntity(unit);
            unit.setPosition(new Coords(4, 5));
            unit.setFacing(0);
            unit.setDeployed(true);
            var hold = new MovePath(game, unit);
            var step = new MovePath(game, unit);
            step.addStep(MoveStepType.FORWARDS);
            var stock = new BasicPathRanker(bot);
            bot.initializePathRankers();
            var shared = new LiveGateway.MovementOptimizer(bot, LiveGateway.STANDARD);
            var paths = new TreeSet<RankedPath>(Comparator.reverseOrder());
            check(stock.getBestPath(paths) == null && shared.getBestPath(paths) == null, "empty");
            var first = new RankedPath(7, step, "first");
            var second = new RankedPath(7, step.clone(), "second");
            var stationary = new RankedPath(7, hold, "hold");
            paths.addAll(List.of(stationary, second, first));
            check(paths.size() == 3 && stock.getBestPath(paths) == first && shared.getBestPath(paths) == first, "distance and creation order");
            var best = new RankedPath(8, hold, "higher");
            paths.add(best);
            check(stock.getBestPath(paths) == best && shared.getBestPath(paths) == best, "rank wins");
            game.setPhase(megamek.common.enums.GamePhase.MOVEMENT);
            var enemy = new megamek.common.loaders.MekFileParser(new java.io.File("data/mekfiles/unit_files.zip"),
                  "meks/3039u/Wolverine WVR-6R.mtf").getEntity();
            var rival = new megamek.common.Player(1, "INJECT");
            game.addPlayer(1, rival);
            enemy.setOwner(rival);
            enemy.setId(2);
            game.addEntity(enemy);
            enemy.setPosition(new Coords(2, 2));
            enemy.setDeployed(true);
            game.getOptions().getOption(megamek.common.options.OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
            var memory = new LiveGateway.TacticalMemory();
            game.setRoundCount(1);
            var unseen = memory.observe(game, owner);
            check(unseen.enemiesVisible() == 0 && unseen.contactsLost() == 0, "hidden by default");
            enemy.setWhoCanSee(new Vector<>(List.of(owner)));
            var observed = memory.observe(game, owner);
            check(observed.enemiesVisible() == 1 && observed.enemy().getFirst().contains("0303"), "spotted");
            enemy.setWhoCanSee(new Vector<>());
            enemy.setPosition(new Coords(7, 7));
            game.setRoundCount(2);
            var lost = memory.observe(game, owner);
            check(lost.contactsLost() == 1 && lost.lastKnown().getFirst().contains("0303")
                  && !lost.toString().contains("0808") && !lost.toString().contains("INJECT"), "last known only");
            var oldArmor = unit.getArmor(1);
            unit.setArmor(oldArmor - 3, 1);
            unit.heat = 8;
            var hit = memory.observe(game, owner);
            check(hit.trends().stream().anyMatch(v -> v.contains("friendly 3"))
                  && hit.events().stream().anyMatch(v -> v.contains("heat")), "damage and heat changes");
            check(hit.equals(memory.observe(game, owner)), "observation idempotence");
            game.setRoundCount(4);
            check(memory.observe(game, owner).lastKnown().isEmpty(), "old contacts expire");
            check(memory.observe(game, rival).events().isEmpty(), "different viewer resets observations");
            unit.setArmor(oldArmor, 1);
            unit.heat = 0;
            var many = Collections.nCopies(100, "Friendly position " + "0".repeat(64));
            var crowded = new LiveGateway.Sitrep(4, 100, 100, 100, many, many, many, many, List.of());
            check(new ObjectMapper().writeValueAsBytes(LiveGateway.TacticalMemory.compact(crowded)).length <= 1600,
                  "large recap bounded");
            var options = new LiveGateway.BotOptions(LiveGateway.BotMode.ADVANCED, LiveGateway.Doctrine.BALANCED,
                  150, 1, 16000, true);
            var json = new ObjectMapper();
            LiveGateway.ChoiceProvider fake = (summary, timeout) -> {
                try {
                    var data = json.readTree(summary);
                    check(data.path("contacts").isEmpty() && !summary.contains("PRIVATE_NAME")
                          && !summary.contains("INJECT") && !summary.contains("higher"), "privacy");
                    check(data.path("preferred").asText().equals("c0"), "stock retained");
                    return CompletableFuture.completedFuture(new LiveGateway.InferenceReply(
                          json.writeValueAsString(Map.of("nonce", data.path("nonce"), "candidateId", "c1")), 100, 20));
                } catch (Exception failure) { throw new AssertionError(failure); }
            };
            var commandCount = new java.util.concurrent.atomic.AtomicInteger();
            LiveGateway.ChoiceProvider commander = (summary, timeout) -> {
                try {
                    var d = json.readTree(summary);
                    check(d.path("recap").path("enemiesVisible").asInt(-1) == 0 && !summary.contains("0808"),
                          "commander and pilot use player view");
                    if (d.has("intents")) {
                        commandCount.incrementAndGet();
                        String order = json.writeValueAsString(Map.of("nonce", d.path("nonce"), "intent", "REGROUP"));
                        return CompletableFuture.completedFuture(new LiveGateway.InferenceReply(order, 80, 20));
                    }
                    check(d.path("intent").asText().equals("REGROUP"), "pilot receives commander intent");
                    return fake.request(summary, timeout);
                } catch (Exception failure) { throw new AssertionError(failure); }
            };
            var coordinated = new LiveGateway.AdvancedSelector(new LiveGateway.BotOptions(options.mode(),
                  options.doctrine(), 1000, 6, 30000, true, true), commander, () -> true);
            check(coordinated.choose(paths, best) == first && coordinated.choose(paths, best) == first
                  && commandCount.get() == 1 && coordinated.stats().calls() == 3, "one command per round");
            game.setRoundCount(5);
            check(coordinated.choose(paths, best) == first && commandCount.get() == 2, "refresh intent");
            var limited = new LiveGateway.AdvancedSelector(new LiveGateway.BotOptions(options.mode(),
                  options.doctrine(), 1000, 1, 10000, true, true), fake, () -> true);
            check(limited.choose(paths, best) == first && limited.stats().calls() == 1, "pilot has budget priority");
            var advanced = new LiveGateway.AdvancedSelector(options, fake, () -> true);
            var alternate = new LiveGateway.MovementOptimizer(bot, advanced);
            check(alternate.getBestPath(paths) == first, "exact alternate");
            check(alternate.getBestPath(paths) == best && advanced.stats().calls() == 1, "request cap");
            var shadow = new LiveGateway.AdvancedSelector(new LiveGateway.BotOptions(LiveGateway.BotMode.SHADOW,
                  options.doctrine(), 200, 2, 16000, true), fake, () -> true);
            check(shadow.choose(paths, best) == best && shadow.stats().disagreements() == 1, "shadow");
            var small = new LiveGateway.AdvancedSelector(new LiveGateway.BotOptions(options.mode(),
                  options.doctrine(), 200, 2, 1024, true), fake, () -> true);
            check(small.choose(paths, best) == best && small.stats().calls() == 0, "token cap");
            var waiting = new CompletableFuture<LiveGateway.InferenceReply>();
            for (LiveGateway.ChoiceProvider bad : Arrays.<LiveGateway.ChoiceProvider>asList(null,
                  (s, t) -> waiting, (s, t) -> CompletableFuture.failedFuture(new LiveGateway.RateLimited()),
                  (s, t) -> CompletableFuture.failedFuture(new java.io.IOException()),
                  (s, t) -> CompletableFuture.completedFuture(new LiveGateway.InferenceReply("oops", 0, 0)),
                  (s, t) -> CompletableFuture.completedFuture(new LiveGateway.InferenceReply("{}", 0, 0)))) {
                var fallback = new LiveGateway.AdvancedSelector(options, bad, () -> true);
                check(fallback.choose(paths, best) == best && fallback.stats().fallbacks() == 1, "fallback");
            }
            check(waiting.isCancelled(), "timeout cancels request");
            var fresh = new java.util.concurrent.atomic.AtomicBoolean(true);
            var stale = new LiveGateway.AdvancedSelector(options, (s, t) -> {
                fresh.set(false);
                return fake.request(s, t);
            }, fresh::get);
            check(stale.choose(paths, best) == best && stale.stats().fallbacks() == 1, "stale");
            var choices = LiveGateway.AdvancedSelector.shortlist(paths, best);
            var context = LiveGateway.AdvancedSelector.describe(unit, options.doctrine(), choices, List.of());
            var valid = json.writeValueAsString(Map.of("nonce", context.nonce(), "candidateId", "c1"));
            for (var invalid : List.of(valid.replace("c1", "nope"), valid + "{}", valid.replace(context.nonce(), "old"),
                  valid.replace("}", ",\"action\":1}"), valid.replace("}", ",\"candidateId\":\"c0\"}"))) {
                try {
                    LiveGateway.AdvancedSelector.parse(invalid, context, choices);
                    throw new AssertionError("Invalid schema accepted");
                } catch (java.io.IOException expected) { }
            }
            for (String url : List.of("http://example.com/v1/chat/completions",
                  "http://127.0.0.1/v1/chat/completions?key=unexpected",
                  "http://name@localhost/v1/chat/completions", "file:///tmp/chat/completions",
                  "https://example.com/v1/chat/completions")) {
                try {
                    new LiveGateway.GatewayProvider(url, "test", "");
                    throw new AssertionError("Unsafe or unauthenticated endpoint accepted");
                } catch (IllegalArgumentException expected) { }
            }
            var started = new CountDownLatch(1);
            var delayed = new CompletableFuture<LiveGateway.InferenceReply>();
            var blocked = new LiveGateway.AdvancedSelector(new LiveGateway.BotOptions(options.mode(),
                  options.doctrine(), 4000, 1, 16000, true), (s, t) -> {
                started.countDown();
                return delayed;
            }, () -> true);
            var independent = new LiveGateway.AdvancedSelector(options, fake, () -> true);
            var pending = CompletableFuture.supplyAsync(() -> blocked.choose(paths, best));
            check(started.await(2, TimeUnit.SECONDS), "first selector started");
            check(independent.choose(paths, best) == first && !pending.isDone(), "independent decisions");
            blocked.cancel();
            check(pending.get(1, TimeUnit.SECONDS) == best && delayed.isCancelled()
                  && blocked.stats().disagreements() == 0 && independent.stats().disagreements() == 1,
                  "cancellation and independent accounting");
            check(!new LiveGateway.BotOptions(options.mode(), options.doctrine(), 5001, 1, 16000, true).valid(),
                  "deadline ceiling");
            System.out.println("Princess characterization, fallback, isolation and cancellation passed");
        } finally {
            bot.die();
        }
    }
}
