"""Exercise the actual MegaMek tables and TTC loader in a temporary data overlay."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

live = Path(__file__).resolve().parents[1]
runtime = Path(os.environ["MEGAMEK_RUNTIME"]).resolve()
probe = """
        Configuration.setUnitsDir(new File(args[0], "mekfiles"));
        Configuration.setArmyTablesDir(new File(args[0], "rat"));
        var catalog = new Catalog("unused", Path.of("live/web"));
        catalog.summaries();
        long deadline = System.nanoTime() + 120_000_000_000L;
        Reply reply;
        do {
            reply = catalog.assignmentTables(3052);
            if (System.nanoTime() > deadline) throw new AssertionError("RAT load timed out");
            if (reply.status() == 202) Thread.sleep(200);
        } while (reply.status() == 202);
        var classic = RandomUnitGenerator.getInstance();
        var fox = classic.getRatMap().get("Clan Fox - BattleMeks");
        System.out.println("Fox entries: " + (fox == null ? null : fox.getUnits()));
        if (fox == null || fox.getUnits().size() != 45 || catalog.mekTables.size() < 2)
            throw new AssertionError("Missing entries or stock RATs");
        var shares = new java.util.HashMap<String, Double>();
        for (int i = 0; i < fox.getUnits().size(); i++) {
            var name = fox.getUnits().get(i);
            var family = name.startsWith("Balg") ? "Balgaire" : name.startsWith("Rabid Fox") ? "Rabid Fox"
                  : name.startsWith("Red Hunter ") ? "Red Hunter" : name.startsWith("Shadow Fox ") ? "Shadow Fox" : name;
            if (!family.equals(name)) {
                var summary = MekSummaryCache.getInstance().getMek(name);
                var mek = new MekFileParser(summary.getSourceFile(), summary.getEntryName()).getEntity();
                if (!name.equals(mek.getShortNameRaw()) || mek.getFailedEquipment().hasNext())
                    throw new AssertionError("Invalid Clan Fox configuration " + name);
            }
            shares.merge(family, fox.getWeights().get(i).doubleValue(), Double::sum);
        }
        for (var family : List.of("Balgaire", "Rabid Fox", "Red Hunter", "Shadow Fox",
              "Mad Cat (Timber Wolf) Prime", "Thor (Summoner) Prime")) {
            double expected = family.endsWith(" Prime") ? 0.03 : 0.18;
            if (Math.abs(shares.getOrDefault(family, 0d) - expected) > 0.00001) throw new AssertionError(shares);
        }
        var icons = new HashSet<Integer>();
        for (var name : List.of("Balgaire Primary", "Shadow Fox Primary", "Red Hunter Primary", "Rabid Fox Primary")) {
            var entry = MekSummaryCache.getInstance().getMek(name);
            var entity = new MekFileParser(entry.getSourceFile(), entry.getEntryName()).getEntity();
            var icon = (java.awt.image.BufferedImage) catalog.unitSprite(entity);
            icons.add(java.util.Arrays.hashCode(icon.getRGB(0, 0, 84, 72, null, 0, 84)));
        }
        if (icons.size() != 4) throw new AssertionError("Expected four different Clan Fox icons");
        var bot = new BotOptions(BotMode.STANDARD, null, 0, 0, 0, false);
        for (var pick : List.of(new OpFor("Clan Fox - BattleMeks", null, 0, 5),
              new OpFor(null, "FS", 3052, 4))) {
            var order = new SetupOrder(null, null, null, null, false, null, null, null, bot, pick, false, null, null, null);
            var rolls = catalog.rollOpposition(order);
            for (var roll : rolls) {
                if (!catalog.summaries()[roll.catalogId()].getName().equals(roll.unit().getShortNameRaw()))
                    throw new AssertionError("Mismatched opponent sprite");
            }
            var units = rolls.stream().map(RolledMek::unit).toList();
            if (units.size() != pick.count()) throw new AssertionError("Short roll");
            var game = new megamek.common.game.Game();
            var board = Board.createEmptyBoard(16, 17);
            game.setBoard(board);
            var occupied = new HashSet<Coords>();
            for (var unit : units) {
                unit.setGame(game);
                if (!occupied.add(practiceTarget(board, unit, occupied))) throw new AssertionError("Overlap");
            }
            System.out.println(pick + " -> " + units.stream().map(Entity::getShortName).toList());
        }
        for (int count : List.of(0, 1, 13)) {
            try {
                catalog.rollOpposition(new SetupOrder(null, null, 1, null, false, null, null, null, bot,
                      new OpFor("Clan Fox - BattleMeks", null, 0, count), false, null, null, null));
                throw new AssertionError("Invalid count or over budget");
            } catch (IllegalArgumentException expected) { }
        }
        System.out.println("RAT checks passed");
        System.exit(0);
"""
with tempfile.TemporaryDirectory() as folder:
    tmp = Path(folder)
    for sub in ("rat", "mekfiles"):
        shutil.copytree(runtime / "data" / sub, tmp / sub, ignore=shutil.ignore_patterns("Clan Fox"))
        shutil.copytree(live / "clan-fox" / sub, tmp / sub / "Clan Fox")
    source = (live / "LiveGateway.java").read_text(encoding="utf8")
    shutil.copytree(live / "clan-fox/sprites", tmp / "units/clan-fox")
    shutil.copytree(runtime / "data/images/units", tmp / "units", dirs_exist_ok=True,
                    ignore=shutil.ignore_patterns("clan-fox", "*.png", "*.jpg", "*.gif"))
    source = source.replace("data/images/units", (tmp / "units").as_posix())
    marker = 'String scenario = System.getenv("MEGAMEK_SCENARIO");'
    assert marker in source
    src = tmp / "LiveGateway.java"
    src.write_text(source.replace(marker, "if (args.length == 1) {" + probe + "}" + marker), encoding="utf8")
    result = subprocess.run(["java", "-Djava.awt.headless=true", "--add-opens", "java.base/java.util=ALL-UNNAMED",
                             "--add-opens", "java.base/java.util.concurrent=ALL-UNNAMED",
                             "-cp", str(runtime / "lib/*"), str(src), str(tmp)], cwd=runtime,
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=220)
    output = result.stdout.decode(errors="replace")
    print(output[-2000:])
    assert result.returncode == 0 and "RAT checks passed" in output
