import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.SimpleFileServer;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import javax.swing.SwingUtilities;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;
import megamek.client.HeadlessClient;
import megamek.client.bot.princess.BasicPathRanker;
import megamek.client.bot.princess.PathRanker.PathRankerType;
import megamek.client.bot.princess.Princess;
import megamek.client.generator.RandomUnitGenerator;
import megamek.client.ratgenerator.RATGenerator;
import megamek.client.ratgenerator.UnitTable;
import megamek.client.bot.princess.RankedPath;
import megamek.common.Configuration;
import megamek.common.DamageInfo;
import megamek.common.Report;
import megamek.common.battleArmor.BattleArmor;
import megamek.common.battleArmor.BattleArmorHandles;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.battlefieldSupport.BFSAssetType;
import megamek.common.battlefieldSupport.BFSArtilleryType;
import megamek.common.battlefieldSupport.BFSSpecial;
import megamek.common.battlefieldSupport.BFSDamage;
import megamek.common.battlefieldSupport.BFSRange;
import megamek.common.CriticalSlot;
import megamek.common.Hex;
import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.NarcPod;
import megamek.common.equipment.AmmoType;
import megamek.common.equipment.MiscType;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.enums.MiscTypeFlag;
import megamek.common.equipment.Mounted;
import megamek.common.interfaces.ILocationExposureStatus;
import megamek.common.equipment.GunEmplacement;
import megamek.common.equipment.WeaponMounted;
import megamek.common.equipment.WeaponType;
import megamek.common.LosEffects;
import megamek.common.HexTarget;
import megamek.common.equipment.Minefield;
import megamek.common.compute.InfantryActionStrengths;
import megamek.common.equipment.ScanMission;
import megamek.common.equipment.ObjectiveMarker;
import megamek.common.equipment.ICarryable;
import megamek.common.rules.RulesScanning;
import megamek.common.Player;
import megamek.common.HitData;
import megamek.common.enums.HitDamageType;
import megamek.common.ToHitData;
import megamek.common.compute.Compute;
import megamek.common.compute.ComputeArc;
import megamek.common.compute.AimedShotLocations;
import megamek.common.enums.AimingMode;
import megamek.common.CalledShot;
import megamek.common.equipment.IArmorState;
import megamek.common.units.AirborneDismountRules;
import megamek.common.units.ConvInfantry;
import megamek.common.units.BuildingTerrain;
import megamek.common.units.IBuilding;
import megamek.common.enums.BasementType;
import megamek.common.units.CraneRules;
import megamek.common.units.Entity;
import megamek.common.units.EntityWeightClass;
import megamek.common.units.EntityMovementMode;
import megamek.common.units.EntityMovementType;
import megamek.common.units.Infantry;
import megamek.common.units.InfantryTransporter;
import megamek.common.units.Mek;
import megamek.common.units.QuadMek;
import megamek.common.icons.Camouflage;
import megamek.client.ui.util.PlayerColour;
import megamek.common.units.LandAirMek;
import megamek.common.units.QuadVee;
import megamek.common.units.Tank;
import megamek.common.units.Targetable;
import megamek.common.net.packets.InvalidPacketDataException;
import megamek.common.actions.AbstractAttackAction;
import megamek.common.actions.SpotAction;
import megamek.common.actions.TripAttackAction;
import megamek.common.actions.GrappleAttackAction;
import megamek.common.actions.BreakGrappleAttackAction;
import megamek.common.actions.JumpJetAttackAction;
import megamek.common.actions.ThrashAttackAction;
import megamek.common.actions.BrushOffAttackAction;
import megamek.common.actions.BAVibroClawAttackAction;
import megamek.common.actions.ProtoMekPhysicalAttackAction;
import megamek.common.actions.PheromoneAttackAction;
import megamek.common.actions.ToxinAttackAction;
import megamek.common.actions.LayExplosivesAttackAction;
import megamek.common.units.BuildingTarget;
import megamek.common.units.BipedMek;
import megamek.common.equipment.MiscMounted;
import megamek.common.options.IOption;
import megamek.common.options.PilotOptions;
import megamek.common.options.Quirks;
import megamek.common.options.WeaponQuirks;
import megamek.common.units.PilotSPAHelper;
import megamek.common.actions.DodgeAction;
import megamek.common.actions.FindClubAction;
import megamek.common.actions.WoodsClearingAttackAction;
import megamek.common.actions.ChargeAttackAction;
import megamek.common.actions.DfaAttackAction;
import megamek.common.actions.ClubAttackAction;
import megamek.common.actions.UnjamTurretAction;
import megamek.common.actions.RepairWeaponMalfunctionAction;
import megamek.common.actions.EntityAction;
import megamek.common.actions.SearchlightAttackAction;
import megamek.common.actions.KickAttackAction;
import megamek.common.actions.PunchAttackAction;
import megamek.common.actions.PushAttackAction;
import megamek.common.actions.TorsoTwistAction;
import megamek.common.actions.FlipArmsAction;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.board.Board;
import megamek.common.board.BoardLocation;
import megamek.common.units.Terrains;
import megamek.common.util.BoardUtilities;
import megamek.common.util.ImageUtil;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.game.GameTurn;
import megamek.common.interfaces.IEntityRemovalConditions;
import megamek.client.ui.tileset.HexTileset;
import megamek.client.ui.tileset.MekTileset;
import megamek.client.ui.tileset.TilesetManager;
import megamek.common.loaders.MapSettings;
import megamek.common.loaders.MekFileParser;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.common.units.Crew;
import megamek.common.moves.MovePath;
import megamek.common.moves.MoveStep;
import megamek.common.ManeuverType;
import megamek.common.units.IAero;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.SmallCraft;
import megamek.common.units.ProtoMek;
import megamek.common.planetaryConditions.*;
import megamek.common.enums.MoveStepType;
import megamek.common.net.packets.Packet;
import megamek.common.net.enums.PacketCommand;
import megamek.common.options.OptionsConstants;
import megamek.server.Server;
import megamek.server.commands.ServerCommand;
import megamek.server.totalWarfare.TWGameManager;
import megamek.server.totalWarfare.TWDamageManager;
import megamek.common.weapons.handlers.DamageFalloff;
import megamek.common.weapons.handlers.AttackHandler;
import megamek.common.weapons.handlers.MissileWeaponHandler;
import megamek.common.weapons.handlers.WeaponHandler;
import megamek.common.weapons.DamageType;

/** Loopback-only, single-player movement fixture. Browser state comes from the native player client. */
public final class LiveGateway extends HeadlessClient {
    private static final String PLAYER = "Companion";
    private PracticePrincess soloPrincess;
    private final TacticalMemory tacticalMemory = new TacticalMemory();
    private static final String TARGET = "Range Target";
    private static final String QUEUED = "queued";
    private static final String FORFEIT_COMMAND = "ttcforfeit";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Map<Integer, UnitTravel> unitTravel = new LinkedHashMap<>();
    private long travelSequence;
    private final Map<Integer, Integer> catalogSprites = new LinkedHashMap<>();
    private CommsInbox comms = new CommsInbox();
    private final String gameId = UUID.randomUUID().toString();
    private final String remoteAddress;
    private final boolean hosted;
    private final Map<String, Receipt> receipts = new LinkedHashMap<>();
    private Receipt waitingMove;
    private int waitingRound;
    private Coords waitingOrigin;
    private int waitingFacing;
    private boolean asyncReports;
    private final Map<String, Shot> declarations = new LinkedHashMap<>();
    private final Map<AttackPair, Set<Integer>> confirmedAttacks = new LinkedHashMap<>();
    private final Map<String, PhysicalOrder> physicalOrders = new LinkedHashMap<>();
    private final Map<String, DeploymentOrder> deploymentOrders = new LinkedHashMap<>();
    private final Set<Integer> pendingDeployments = new HashSet<>();
    private final Deque<PhaseReport> reportHistory = new ArrayDeque<>();
    private final Map<GamePhase, PhaseReport> phaseReports = new EnumMap<>(GamePhase.class);
    private final Map<Integer, String> twistOrders = new HashMap<>();
    private final Set<Integer> firedThisRound = new HashSet<>();
    private final Set<Integer> physicalThisRound = new HashSet<>();
    private final Set<String> phasePasses = new HashSet<>();
    private int activeRound = -1;
    private String firingReport = "";
    private String physicalReport = "";
    private final Set<GamePhase> acknowledgedReports = EnumSet.noneOf(GamePhase.class);
    private Snapshot snapshot;
    private MatchOutcome outcome;
    private boolean victoryPhaseReached;
    private boolean surrenderPending;
    private Server soloServer;
    private Integer soloBspLimit;
    private ManagedGame supportManager;
    private ManagedGame localMatch;
    private static final int SUPPORT_FIRE = -1;
    private static final int SUPPORT_NARC = -2;
    private static final int SUPPORT_INDIRECT = -3;
    private static final int SUPPORT_ARROW = -100;
    private HeadlessClient soloOpponent;
    private Board terrainBoard;
    private long terrainVersion;
    private TerrainArt terrainArt;
    private List<MapHex> terrain = List.of();
    private long revision;

    private record Unit(int id, String name, int x, int y, int facing, boolean movable,
                        boolean friendly, boolean fireable, boolean physical, int armor, Heat heat, List<ArcHex> arcs,
                        List<LocationStatus> locations, Movement movement, String sprite, boolean conventionalInfantry, boolean canPlan, boolean moved, VehicleFire vehicleFire, MekFire mekFire, AdvancedStatus advancedStatus, SupportStatus support, TransportStatus transport, PathHex trailer, AssetTransportStatus assetTransport, List<Integer> firingLevels, List<GunnerySetting> gunnery,
                        List<Recovery> recovery, List<CrewStatus> crew, PhysicalControls physicalControls, boolean findClub, Conversion conversion) {}
    private record PhysicalControls(List<Integer> facings, int current, boolean dodge, List<PathHex> woods, String demolition, boolean meleeMaster) {}

    private PhysicalControls physicalControls(Entity entity) {
        var facings = entity instanceof Mek && OptionsConstants.RULES_CORE.equals(getGame().getOptions().stringOption(OptionsConstants.RULES_SYSTEM))
              && entity.canChangeSecondaryFacing() && entity.getCrew().isActive()
              ? java.util.stream.IntStream.range(0, 6).filter(entity::isValidSecondaryFacing).boxed().toList() : List.<Integer>of();
        var woods = new ArrayList<PathHex>();
        if (WoodsClearingAttackAction.hasWorkingSaw(entity)) {
            for (var hex : entity.getPosition().allAdjacent()) {
                if (getBoard().contains(hex) && WoodsClearingAttackAction.canClearWoods(getGame(), entity, hex, entity.getBoardId()) == null) {
                    woods.add(new PathHex(hex.getX(), hex.getY()));
                }
            }
        }
        return new PhysicalControls(facings, entity.getSecondaryFacing(), entity instanceof Mek && !entity.isProne()
              && entity.hasAbility(OptionsConstants.PILOT_DODGE_MANEUVER), woods,
              demolitionAction(entity) == null ? null : ((Infantry) entity).turnsLayingExplosives >= 0
                    ? "Finish demolition charges" : "Start demolition charges",
              entity.getCrew() != null && entity.hasAbility(OptionsConstants.PILOT_MELEE_MASTER));
    }
    private record CrewStatus(String name, int piloting, int gunnery, int hits, String condition, Ejection ejection, List<String> traits) {}
    private record Recovery(int id, String label) {}

    private static List<CrewStatus> crewStatus(Entity unit) {
        var crew = unit.getCrew();
        if (crew == null || unit instanceof BattlefieldSupportAsset) return List.of();
        var slots = new ArrayList<CrewStatus>();
        for (int i = 0; i < crew.getSlotCount(); i++) {
            if (crew.isMissing(i)) continue;
            slots.add(new CrewStatus(crew.getName(i), crew.getPiloting(i), crew.getGunnery(i), crew.getHits(i),
                  crew.isDead(i) ? "Dead" : crew.isEjected() ? "Exited" : unit.isPendingAbandon() ? "Abandonment pending"
                        : crew.isUnconscious(i) ? "Unconscious" : "Conscious", i == 0 ? ejection(unit) : null, slots.isEmpty() ? activeTraits(unit) : List.of()));
        }
        return slots;
    }

    private static List<Recovery> recoveryOptions(Entity entity) {
        if (!(entity instanceof Tank tank)) return List.of();
        var actions = new ArrayList<Recovery>();
        if (tank.canClearTurret()) actions.add(new Recovery(-1, "Clear turret jam"));
        if (tank.canUnjamWeapon()) {
            for (var weapon : tank.getJammedWeapons()) {
                int id = tank.getEquipmentNum(weapon);
                actions.add(new Recovery(id, "Clear " + weapon.getName() + " jam (" + mountLocation(tank, weapon) + " #" + id + ")"));
            }
        }
        return actions;
    }
    private record Directional(int id, String location, int facing, boolean full) {}
    private record MekFire(int facing, List<Integer> facings, boolean canFlip, List<Directional> mounts) {}
    private record MekOrder(Integer facing, boolean flipArms, Map<Integer,Integer> mounts) {}
    private record Turret(int facing, boolean adjustable) {}
    private record VehicleFire(Turret main, Turret front) {}
    private record TurretOrder(Integer main, Integer front) {}
    private record VehiclePreview(String gameId, int unit, Integer target, TurretOrder turrets, MekOrder mek, Map<Integer, Integer> ammo, Integer firingLevel, List<FirePick> plan, boolean illuminate) {}
    private record VehicleFirePreview(List<Weapon> weapons, List<ArcHex> arcs, Integer range, String sight, boolean light) {}
    private record SupportStatus(int mp, int reverseMp, int tmm, int threshold, int check, int originalCheck,
                                 String grade, int skill, String movement, String range, String damage, String specials,
                                 int bsp, int bv, Integer elevation, boolean jump, boolean nimble) {}

    private static boolean supportHas(BattlefieldSupportAsset asset, String code) {
        return asset.getSpecials().stream().anyMatch(special -> isSpecial(special.code(), code));
    }

    static int supportResistedDamage(BattlefieldSupportAsset asset, int damage, HitDamageType type, boolean areaEffect) {
        boolean missile = type == HitDamageType.DAMAGE_MISSILE || type == HitDamageType.DAMAGE_ARMOR_PIERCING_MISSILE;
        boolean resist = areaEffect && supportHas(asset, "RCA") || switch (type) {
            case DAMAGE_ENERGY, DAMAGE_PHYSICAL, DAMAGE_PHYSICAL_NONATTACK -> supportHas(asset, "RFA");
            case DAMAGE_BALLISTIC, DAMAGE_ARMOR_PIERCING -> supportHas(asset, "BRA");
            case DAMAGE_HEAT -> supportHas(asset, "FireResistant") || supportHas(asset, "RFA");
            default -> missile && (supportHas(asset, "BRA") || supportHas(asset, "RCA"));
        };
        return resist ? Math.ceilDiv(damage, 2) : damage;
    }

    private static int supportSpecialValue(BattlefieldSupportAsset asset, String code) {
        return asset.getSpecials().stream().filter(special -> isSpecial(special.code(), code))
              .mapToInt(special -> special.intValue().orElse(0)).max().orElse(0);
    }

    private static int supportEcmLimit(int bsp) {
        return bsp <= 64 ? 1 : bsp <= 96 ? 2 : bsp <= 128 ? 3 : 4;
    }

    private static boolean nimbleSupport(BattlefieldSupportAsset asset) {
        return asset.getSpecials().stream().anyMatch(special -> isSpecial(special.code(), "Nimble"));
    }

    private static boolean supportInfantryTarget(Entity unit) {
        return unit instanceof BattlefieldSupportAsset asset && supportInfantry(asset);
    }

    private static boolean supportInfantry(BattlefieldSupportAsset asset) {
        return asset.getAssetType() == BFSAssetType.CONV_INFANTRY || asset.getAssetType() == BFSAssetType.BATTLE_ARMOR;
    }

    private static boolean noTurret(String code) {
        return isSpecial(code, "NoTurret");
    }

    private static boolean isSpecial(String code, String normalized) {
        return code.replace(" ", "").replace("_", "").equalsIgnoreCase(normalized);
    }

    private static SupportStatus supportStatus(BattlefieldSupportAsset asset) {
        var profile = supportProfile(asset, asset.isVeteranCrew());
        return new SupportStatus(asset.getMp(), reverseSupportMp(asset.getMp()), asset.getTmm(), asset.getThreshold(),
              asset.getDestroyCheck(), asset.getODestroyCheck(), profile.grade(), profile.target(),
              asset.getMovementDisplay(), asset.getRangeDisplay(), asset.getDamageDisplay(),
              asset.getSpecialsDisplay(), profile.bsp(), profile.bv(), supportVtol(asset) ? asset.getElevation() : null,
              asset.isJumpMode(), nimbleSupport(asset));
    }
    private enum TransportAction { LOAD, UNLOAD }
    private record TransportOrder(TransportAction action, int passenger, Integer direction) {}
    private record Passenger(int id, String name, PathHex hex) {}
    private record TransportStatus(List<Passenger> aboard, List<Passenger> load, List<Passenger> unload) {}
    private record AssetTransportStatus(int capacity, int used, List<Passenger> aboard, List<Passenger> load,
                                        List<Passenger> unload, List<Integer> pending) {}
    private record PopupView(int unit, String name, PathHex hex, boolean underground, boolean canReveal,
                             boolean canHide, Boolean pending, List<PathHex> relocation) {}
    record DisplacementChoice(int unit, String name, PathHex origin, List<PathHex> destinations) {}
    record DisplacementOrder(String gameId, int round, int unit, PathHex origin, PathHex destination) {}
    private record PopupOrder(String gameId, int round, int unit, boolean reveal, PathHex relocation) {}
    private record AssetTransportOrder(String gameId, int round, int unit, int passenger, TransportAction action) {}
    record ForcedEntry(Coords approach, Coords destination, int heading, int facing, int cost, boolean deliberate) {
        EntityMovementType movement(Entity mek) {
            return cost > mek.getWalkMP() ? EntityMovementType.MOVE_RUN : EntityMovementType.MOVE_WALK;
        }
    }
    private record UrbanMoveOrder(Coords position, int round, int elevation, Coords destination, ForcedEntry entry) {
        UrbanMoveOrder(Coords position, int round, int elevation, Coords destination) {
            this(position, round, elevation, destination, null);
        }
    }

    private record Movement(int walk, int run, int jump, Boolean prone, boolean vehicle, boolean minimalGroundMove, Integer altitude, Integer roofAccess, boolean lateral, boolean unjam, boolean charge, boolean dfa, int sprint, boolean carefulStand, Boolean climb, boolean hullDown, int swim, Flight flight) {}
    private enum MoveMode { AUTO, WALK, RUN, SPRINT, SWIM, JUMP, REVERSE, LATERAL }
    private enum Posture { GET_UP, CAREFUL_STAND, GO_PRONE }
    private record TravelHex(int x, int y, int facing) {}
    private record UnitTravel(long sequence, TravelHex origin, List<TravelHex> steps) {}
    private record UnloadSite(Integer direction, PathHex hex) {}
    private record Plot(MovePath path, int budget, int used, List<UnloadSite> unloadSites, Integer roofElevation, PathHex carefulDestination, ForcedEntry entry) {
        int facing() { return entry == null ? path.getFinalFacing() : entry.facing(); }
        String movement() { return entry == null ? path.getLastStepMovementType().name() : entry.movement(path.getEntity()).name(); }
        Plot(MovePath path, int budget, int used, List<UnloadSite> sites, Integer roof, PathHex careful) {
            this(path, budget, used, sites, roof, careful, null);
        }
        Plot(MovePath path, int budget, int used) {
            this(path, budget, used, List.of(), null, null);
        }
    }
    record PathHex(int x, int y) {}
    private record MovePreview(int used, int remaining, int facing, String movementType,
                               boolean canCommit, List<PathHex> route, List<UnloadSite> unloadSites, boolean forcedEntry, List<MoveStepType> maneuvers, String impactRoll, List<Handling> handling, Flight flight, List<Integer> torsoOffsets) {}
    private record Handling(MoveStepType action, int target, int location, int carrier, String label) {}
    private record ArmorValue(int current, int original) {}
    private record LocationStatus(String code, String name, ArmorValue front, ArmorValue rear,
                                  ArmorValue structure, boolean destroyed, List<CriticalStatus> criticals) {}
    private record CriticalAmmo(String name, int remaining, int capacity, int usable) {}
    private record CriticalStatus(int slot, String name, List<String> damage, List<CriticalAmmo> ammo) {}
    private record ArcHex(int x, int y, boolean front, List<Integer> weapons) {}
    private record Heat(int current, int buildup, int dissipation) {}
    private record AttackPair(int unit, int target) {}
    private record FiringLine(int unit, int target, int weapons) {}
    private record MapHex(String terrain, int elevation, int woods, int smoke) {}
    private record Snapshot(int width, int height, String phase, int round, List<Unit> units,
                            String turn, boolean canPass, List<DeploymentUnit> deployments, List<MapHex> terrain,
                            List<PathHex> sensorContacts, String conditions, PreOrders preOrders, PointBlank pointBlank, ServerDecision decision, MapOrders mapOrders, List<Objective> objectives) {}
    private record EmbarkOption(int unit, String name, int capacity) {}
    private record DeploymentUnit(int id, String name, int facing, List<PathHex> zone, boolean supportAsset,
                                  int transportCapacity, List<EmbarkOption> embarkedChoices, String sprite) {}
    private record DeploymentOrder(String gameId, String id, int unit, int x, int y, int facing, List<Integer> passengers) {
        private DeploymentOrder {
            passengers = passengers == null ? List.of() : List.copyOf(passengers);
        }
    }
    private record PhaseReport(int round, String phase, String text) {}
    private record FinalUnit(String name, String player, String status) {}
    private record MatchOutcome(String result, List<String> winners, List<FinalUnit> units, String report) {}
    private record CancelMove(String gameId, String id) {}
    private record PhasePass(String gameId, int round, GamePhase phase, Integer unit, Boolean reveal,
                             Map<Integer, Integer> ghosts, Map<String,String> declarations,
                             Map<Integer,Commitment> buildings, Map<Integer,ScanOrder> scans, List<Objective> objectives, List<Placement> placements) {}
    private record GhostOption(int id, String name) {}
    private record PreOrders(int unit, String name, boolean hidden, boolean revealing, List<GhostOption> gear,
                             List<GhostOption> targets, List<Declaration> declarations, List<BuildingOrder> buildings, List<ScannerChoice> scanners) {}
    private record Command(String gameId, String id, int unit, int x, int y, MoveMode mode, Integer facing,
                           List<PathHex> route, boolean standStill, Posture posture, Integer elevation, TransportOrder transport, boolean carefulEntry, boolean failEntry, boolean unjam, MoveStepType maneuver, Integer impactTarget, Integer convertTo, Boolean climb, Handling handling, List<String> flight, Integer torsoOffset) {}
    private record Receipt(Command command, String status, long revision, int facing, PathHex flightEnd) {
        Receipt(Command command, String status, long revision, int facing) {
            this(command, status, revision, facing, null);
        }
    }
    private record Ready(String gameId, String report, Integer round) {}
    private record Surrender(String gameId) {}
    private record PhysicalOrder(String gameId, String id, int unit, Integer target, String attack, Integer facing, PathHex woods, boolean illuminate) {}
    private record PhysicalOption(String id, String name, String toHit, String modifiers, boolean available) {}
    private record PhysicalChoice(PhysicalOption option, EntityAction action) {
        static PhysicalChoice of(String id, String label, ToHitData roll, EntityAction action) {
            return new PhysicalChoice(new PhysicalOption(id, label, roll.getValueAsString(), roll.getDesc(),
                  !roll.cannotSucceed() && roll.getValue() <= 12), action);
        }
    }

    private enum PhysicalAttack {
        LEFT_PUNCH("Left punch", PunchAttackAction.LEFT),
        RIGHT_PUNCH("Right punch", PunchAttackAction.RIGHT),
        BOTH_PUNCHES("Punch with both arms", PunchAttackAction.BOTH),
        LEFT_REAR_KICK("Left rear kick", KickAttackAction.LEFT_MULE),
        RIGHT_REAR_KICK("Right rear kick", KickAttackAction.RIGHT_MULE),
        LEFT_KICK("Left kick", KickAttackAction.LEFT),
        RIGHT_KICK("Right kick", KickAttackAction.RIGHT),
        PUSH("Push", 0);

        final String label;
        final int side;

        PhysicalAttack(String label, int side) {
            this.label = label;
            this.side = side;
        }

        PhysicalChoice choice(megamek.common.game.Game game, int unit, Entity target) {
            return switch (this) {
                case LEFT_PUNCH, RIGHT_PUNCH -> PhysicalChoice.of(name(), label,
                      PunchAttackAction.toHit(game, unit, target, side, false),
                      new PunchAttackAction(unit, target.getId(), side));
                case BOTH_PUNCHES -> {
                    var left = PunchAttackAction.toHit(game, unit, target, PunchAttackAction.LEFT, false);
                    var right = PunchAttackAction.toHit(game, unit, target, PunchAttackAction.RIGHT, false);
                    var option = new PhysicalOption(name(), label,
                          "Left " + left.getValueAsString() + " / Right " + right.getValueAsString(),
                          "Left: " + left.getDesc() + " | Right: " + right.getDesc(),
                          !left.cannotSucceed() && !right.cannotSucceed() && left.getValue() <= 12 && right.getValue() <= 12);
                    yield new PhysicalChoice(option, new PunchAttackAction(unit, target.getId(), side));
                }
                case LEFT_KICK, RIGHT_KICK, LEFT_REAR_KICK, RIGHT_REAR_KICK -> PhysicalChoice.of(name(), label,
                      KickAttackAction.toHit(game, unit, target, side),
                      new KickAttackAction(unit, target.getId(), side));
                case PUSH -> PhysicalChoice.of(name(), label, PushAttackAction.toHit(game, unit, target),
                      new PushAttackAction(unit, target.getId(), target.getPosition()));
            };
        }
    }
    private record AssetArtilleryOption(int unit, String name, String artillery, List<PathHex> legal, boolean structure, List<PathHex> roofs) {}
    private record AssetArtilleryOrder(String gameId, int round, int unit, int x, int y, boolean structure, boolean roof) {}
    private record ArtilleryOrder(String gameId, String id, int round, int x, int y, int slot) {}
    private record ArtilleryInventory(String name, boolean available, boolean canDeclare, PathHex predesignated,
                                      boolean setupRequired, List<PathHex> designated, boolean designatedOnly, List<PathHex> legalHexes,
                                      boolean requiresTag, Integer arrivalRound, int slot, int quota) {}
    private record AirOrder(String gameId, String id, int round, Integer target, Integer x, Integer y, SupportStrikeCard card) {}
    private record MineOrder(String gameId, int x, int y, Integer slot) {}
    private record MineInventory(String name, boolean setupRequired, PathHex knownHex, int remaining, int slot) {}
    private record MineCard(int startGroups, int targetNumber) {}
    private record MineClearChoice(int unit, String unitName, int weapon, int ammo, String name, PathHex hex, int targetNumber) {}
    private record MineClearOrder(String gameId, int round, int unit, int weapon, int ammo, PathHex hex) {}
    private record MineClearShot(MineClearChoice choice, int round) {}
    private record MineRoll(int owner, int slot, int roll, int target) {
        boolean hit() { return roll >= target; }
    }
    private record MineVisit(Coords cell, List<MineRoll> rolls) {}
    private record MineRoute(List<MineVisit> visits, Coords interruption) {}
    private record MineInterruption(int round, Coords position) {}
    private record StrafeOrder(String gameId, String id, int round, List<PathHex> hexes) {}
    private record StrikeAvailability(boolean available, boolean canDeclare, int remaining, int launchesLeft) {}
    private record AerospaceDecision(String gameId, int round, boolean lock, String attackId,
                                     SupportStrikeCard cover, String id) {}
    private record HostedAirOption(SupportStrikeCard card, AirInventory inventory, int remaining) {}
    private record IncomingAerospace(String id, String name, String attacker, int lightTarget, int heavyTarget) {}
    private record HostedCoverOption(SupportStrikeCard card, int remaining) {}
    private record HostedAerospace(List<HostedAirOption> offense, List<HostedCoverOption> cover,
                                   List<IncomingAerospace> incoming, boolean lockRequired, boolean waiting,
                                   boolean canFinishDefense, boolean blocksFire) {}
    private record HostedAttack(int owner, String id, SupportStrikeCard card) {}
    private record AssignedCover(int owner, String attackId, SupportStrikeCard card) {}
    private record AirCoverOrder(String gameId, int round, boolean intercept) {}
    private record AirCoverInventory(String name, boolean available, String incomingStrike, String target, Integer targetNumber) {}
    private record AirInventory(String name, boolean available, boolean canDeclare, List<Integer> targets, List<PathHex> structures) {}
    private record AssetTagOrder(String gameId, int round, int unit, Integer target) {}
    private record AssetTagResult(int unit, int target, int roll, int needed, boolean hit) {}
    private record AssetTagOption(int unit, String name, Map<Integer, Integer> targets, AssetTagResult result) {}
    private record ArtillerySpotOrder(String gameId, int round, int unit, int x, int y) {}
    private record ArtillerySpotter(int unit, String name, PathHex spot) {}
    private record ArtillerySetup(String gameId, List<PathHex> hexes, int slot) {}
    private record PendingArtillery(ArtilleryOrder order, int owner, BoardLocation target, boolean predesignated) {}
    private record Shot(String gameId, String id, int unit, Integer target,
                        @JsonAlias("weapon")
                        @JsonFormat(with = JsonFormat.Feature.ACCEPT_SINGLE_VALUE_AS_ARRAY) List<Integer> weapons, TurretOrder turrets, MekOrder mek, Map<Integer, Integer> ammo, boolean spot, Integer firingLevel, Integer recovery, List<FirePick> plan, boolean findClub, boolean illuminate) {
        private Shot {
            weapons = weapons == null ? List.of() : weapons;
        }
    }

    private record AdvancedStatus(List<DumpBin> ammo, List<EquipmentModes> equipment, boolean ammoDumping, SensorPanel sensors, NetworkPanel network) {}
    private record SensorPanel(String current, int next, List<SensorChoice> choices, boolean enabled) {}
    private record SensorChoice(int id, String name, boolean available) {}
    private record DumpBin(int id, String name, String location, int remaining, boolean pending, boolean dumping, boolean enabled) {}
    private record EquipmentModes(int id, String name, String location, String current, Integer pending,
                                  List<ModeChoice> choices, boolean enabled) {}
    private record EquipmentOrder(String gameId, int unit, int equipment, Integer mode, Boolean dump, Integer sensor, Integer network, Integer round, GamePhase phase) {}
    private record ModeOrder(String gameId, int unit, Map<Integer, Integer> modes, Map<Integer, Boolean> charges) {}
    private record ModeChoice(int id, String name, boolean immediate) {}
    private record WeaponModes(int current, int selected, List<ModeChoice> choices) {}
    private record AmmoChoice(int id, String name, int remaining) {}
    private record GunnerySetting(int id, String name, String location, Integer linked, List<AmmoChoice> ammoChoices,
                                  WeaponModes modes, EquipmentModes capacitor, String charge) {}
    private record FirePick(int weapon, int target, Integer aim, Integer call) {}
    private record Precision(String label, Integer aim, Integer call) {}
    private record Weapon(int id, String name, String toHit, String modifiers, boolean available, int heat,
                          String mount, Integer ammoRemaining, List<AmmoChoice> ammoChoices, WeaponModes modes, Integer target, List<Precision> precision) {}
    private record Reply(int status, Object body) {}

    private LiveGateway(int port) {
        super(PLAYER, "127.0.0.1", port);
        setSendDoneOnVictoryAutomatically(false);
        remoteAddress = null;
        hosted = false;
    }

    private LiveGateway(String name, int port) {
        super(name, "127.0.0.1", port);
        remoteAddress = null;
        hosted = true;
        setSendDoneOnVictoryAutomatically(false);
    }

    private LiveGateway(ServerConnection target) {
        super(target.name(), target.host(), target.port());
        setSendDoneOnVictoryAutomatically(false);
        hosted = false;
        remoteAddress = target.host() + " · " + target.port();
    }

    @Override
    protected void handlePacket(Packet packet) {
        var previousPhase = getGame().getPhase();
        super.handlePacket(packet);
        if (packet.command() == PacketCommand.CLIENT_FEEDBACK_REQUEST
              && packet.getObject(0) == PacketCommand.CFR_HIDDEN_PBS
              && packet.getObject(1) instanceof Integer source && source != Entity.NONE
              && packet.getObject(2) instanceof Integer target) {
            var attacker = getGame().getEntity(source);
            var defender = getGame().getEntity(target);
            if (attacker == null || attacker.getOwnerId() != getLocalPlayerNumber() || defender == null) {
                sendHiddenPBSCFRResponse(null);
            } else {
                pointBlank = new PointBlank(UUID.randomUUID().toString(), source, target, attacker.getShortName(),
                      defender.getShortName(), reactionWeapons(attacker, defender));
            }
        }
        if (getGame().getPhase() != previousPhase) {
            pointBlank = null;
            decisions.clear();
            // The round can advance before the server closes the current deployment turn.
            phasePasses.clear();
        }
        if (packet.command() == PacketCommand.CLIENT_FEEDBACK_REQUEST && packet.getObject(0) != PacketCommand.CFR_HIDDEN_PBS) {
            try {
                receiveDecision(packet);
            } catch (InvalidPacketDataException invalid) {
                System.err.println("Invalid MegaMek decision request: " + invalid.getMessage());
            }
        }
        if (packet.command() == PacketCommand.CHAT && packet.getObject(0) instanceof String text && !text.isBlank()) {
            comms.add(CommsChannel.SERVER, "MegaMek", "", text.substring(0, Math.min(text.length(), 2000)));
        }
        if (packet.command() == PacketCommand.CHANGE_HEX || packet.command() == PacketCommand.CHANGE_HEXES) {
            terrainBoard = null;
        }
        var phase = getGame().getPhase();
        int round = getGame().getRoundCount();
        if (previousPhase.isLounge() && !phase.isLounge()) {
            tacticalMemory.reset();
            outcome = null;
            victoryPhaseReached = false;
            surrenderPending = false;
        }
        if (packet.command() == PacketCommand.END_OF_GAME) captureOutcome();
        if (phase.isVictory()) victoryPhaseReached = true;
        if (round != activeRound) {
            activeRound = round;
            firedThisRound.clear();
            twistOrders.clear();
            physicalThisRound.clear();
            acknowledgedReports.clear();
            confirmedAttacks.clear();
        }
        if (phase != previousPhase && phase.isReport() && !phase.isVictory()) {
            String text = phaseReport == null ? "" : plainReport(phaseReport);
            var report = new PhaseReport(round, phase.name(), text);
            phaseReports.put(phase, report);
            if (asyncReports) {
                reportHistory.addLast(report);
                if (reportHistory.size() > 40) reportHistory.removeFirst();
            }
            if (phase.isFiringReport()) firingReport = text;
            if (phase.isPhysicalReport()) physicalReport = text;
            if (asyncReports && !phase.isInitiativeReport() && acknowledgedReports.add(phase)) sendDone(true);
        }
        refresh();
        releaseWaitingMove();
    }

    @Override
    protected void receiveEntityUpdate(Packet packet) throws InvalidPacketDataException {
        int id = packet.getIntValue(0);
        var before = getGame().getEntity(id);
        var path = packet.getUnitLocationVector(2);
        super.receiveEntityUpdate(packet);
        var after = getGame().getEntity(id);
        if (before == null || after == null || before.getPosition() == null || after.getPosition() == null) return;
        boolean privateEnemyPath = getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_DOUBLE_BLIND)
              && (getLocalPlayer() == null || after.getOwner() == null || after.getOwner().isEnemyOf(getLocalPlayer()));
        if (privateEnemyPath || !canDisplay(after)) {
            unitTravel.remove(id);
            return;
        }
        if (before.getBoardId() != after.getBoardId() || !before.getPosition().equals(after.getPosition())) {
            unitTravel.remove(id);
        }
        if (path == null || path.isEmpty() || before.getBoardId() != after.getBoardId()) return;
        var board = getGame().getBoard(after.getBoardId());
        if (board == null || path.stream().anyMatch(step -> step.boardId() != after.getBoardId()
              || step.coords() == null || !board.contains(step.coords()))) return;
        var origin = travelHex(before.getPosition(), before.getFacing());
        var steps = new ArrayList<TravelHex>();
        var last = origin;
        for (var step : path) {
            var point = travelHex(step.coords(), step.facing());
            if (!point.equals(last)) steps.add(point);
            last = point;
        }
        var destination = travelHex(after.getPosition(), after.getFacing());
        if (last.x() != destination.x() || last.y() != destination.y()) return;
        if (last.facing() != destination.facing()) steps.add(destination);
        if (!steps.isEmpty()) unitTravel.put(id, new UnitTravel(++travelSequence, origin, List.copyOf(steps)));
    }

    private static TravelHex travelHex(Coords position, int facing) {
        return new TravelHex(position.getX(), position.getY(), facing);
    }

    @Override
    protected void receiveAttack(Packet packet) throws InvalidPacketDataException {
        super.receiveAttack(packet);
        if (!getGame().getPhase().isFiring() || packet.getBooleanValue(1)) {
            return;
        }
        for (EntityAction action : packet.getEntityActionList(0)) {
            if (action instanceof WeaponAttackAction weapon && weapon.getTargetType() == Targetable.TYPE_ENTITY) {
                var pair = new AttackPair(weapon.getEntityId(), weapon.getTargetId());
                confirmedAttacks.computeIfAbsent(pair, key -> new LinkedHashSet<>()).add(weapon.getWeaponId());
            }
        }
    }

    private void refresh() {
        var board = getBoard();
        if (board == null || board.getWidth() == 0 || getLocalPlayer() == null) {
            return;
        }
        tacticalMemory.observe(getGame(), getLocalPlayer());
        var turn = getMyTurn();
        var units = getEntitiesVector().stream()
              .filter(unit -> unit.getPosition() != null && canDisplay(unit)).map(unit -> {
            boolean owned = unit.getOwnerId() == getLocalPlayerNumber();
            boolean friendly = owned || hosted && unit.getOwner() != null && !unit.getOwner().isEnemyOf(getLocalPlayer());
            boolean canAct = owned && isMyTurn() && turn != null && turn.isValidEntity(unit, getGame());
            boolean fireable = canAct && getGame().getPhase().isFiring()
                  && !(unit instanceof BattlefieldSupportAsset && unit.isUnloadedThisTurn());
            boolean canMove = !(unit instanceof BattlefieldSupportAsset asset && asset.isImmobileAsset());
            boolean canPlan = canMove && asyncReports && owned && getGame().getPhase().isMovement()
                  && (canAct || !isMyTurn() && unit.isSelectableThisTurn() && unit.isEligibleForMovement());
            return new Unit(unit.getId(), unit.getShortName(), unit.getPosition().getX(), unit.getPosition().getY(),
                  unit.getFacing(), canMove && canAct && getGame().getPhase().isMovement(), friendly, fireable,
                  canAct && getGame().getPhase().isPhysical(), unit.getTotalArmor(), owned ? new Heat(unit.getHeat(), unit.heatBuildup,
                        unit.getHeatCapacityWithWater()) : null, fireable ? firingArcs(unit, board) : List.of(),
                  locationStatus(unit, owned), canMove && (canPlan || canAct && getGame().getPhase().isMovement())
                        ? new Movement(unit.getWalkMP(), unit.getRunMP(), unit.getJumpMP(),
                              unit instanceof Mek ? unit.isProne() : null, unit instanceof Tank,
                              unit instanceof ConvInfantry infantry && infantry.hasMinimalGroundMP(),
                              canAdjustAltitude(unit) ? unit.getElevation() : null, roofAccess(unit, board),
                              unit instanceof QuadMek && new MovePath(getGame(), unit).canShift(), unit.canUnjamRAC(), unit.canCharge(), unit.canDFA(),
                              sprintBudget(unit), carefulStand(unit), climbMode(unit), unit.isHullDown(), swimBudget(unit), flight(unit, null)) : null,
                  spriteUrl(unit), unit instanceof ConvInfantry, canPlan, unit.isDone(),
                  fireable && unit instanceof Tank tank ? vehicleFire(tank) : null,
                  fireable && unit instanceof Mek mek ? mekFire(mek) : null,
                  owned ? advancedStatus(unit) : null, unit instanceof BattlefieldSupportAsset asset ? supportStatus(asset) : null,
                  owned ? transportStatus(unit, canAct || canPlan) : null, trailerHex(unit, unit.getPosition(), unit.getFacing()),
                  owned && supportManager != null ? supportManager.assetTransportStatus(unit.getId()) : null,
                  fireable ? interiorFiringLevels(unit) : List.of(),
                  fireable && !(unit instanceof BattlefieldSupportAsset) ? gunnerySettings(unit) : List.of(),
                  fireable ? recoveryOptions(unit) : List.of(), owned ? crewStatus(unit) : List.of(),
                  canAct && getGame().getPhase().isPhysical() ? physicalControls(unit) : null,
                  fireable && unit instanceof Mek && FindClubAction.canMekFindClub(getGame(), unit.getId()), conversion(unit, canMove && (canAct || canPlan)));
        }).toList();
        var phase = getGame().getPhase();
        var currentTurn = getGame().getTurn();
        var currentPlayer = currentTurn == null ? null : getGame().getPlayer(currentTurn.playerId());
        String turnLabel = !phase.usesTurns() ? "" : isMyTurn() ? "Your turn"
              : currentPlayer == null ? "" : currentPlayer.getName() + "'s turn";
        var report = phaseReports.get(phase);
        int displayedRound = report == null ? getGame().getRoundCount() : report.round();
        if (terrainBoard != board) {
            terrainBoard = board;
            terrain = mapTerrain(board);
            terrainVersion++;
        }
        var sensorContacts = getEntitiesVector().stream()
              .filter(unit -> unit.getPosition() != null && isSensorContact(unit))
              .map(unit -> new PathHex(unit.getPosition().getX(), unit.getPosition().getY())).distinct().toList();
        var next = new Snapshot(board.getWidth(), board.getHeight(), phase.name(),
              displayedRound, units, turnLabel, canPass(phase), deployableUnits(board, turn), terrain, sensorContacts, describeConditions(getGame().getPlanetaryConditions()), preOrders(phase), pointBlank, decisions.isEmpty() ? null : decisions.getFirst().view(), mapOrders(phase), objectives());
        if (!next.equals(snapshot)) {
            snapshot = next;
            revision++;
            receipts.replaceAll((id, receipt) -> {
                if (!receipt.status().equals(QUEUED)) {
                    return receipt;
                }
                var command = receipt.command();
                if (command.flight() != null) {
                    var craft = getGame().getEntity(command.unit());
                    boolean gone = craft == null || craft.getPosition() == null || craft.isOffBoard()
                          || craft.getTransportId() != Entity.NONE;
                    if (!gone && phase.isMovement() && !craft.isDone()) return receipt;
                    boolean leaving = command.flight().stream().anyMatch(step -> step.startsWith("DOCK/")
                          || step.startsWith("RECOVER/") || step.startsWith("JOIN/")
                          || step.equals("RETURN") || step.equals("OFF") || step.equals("EJECT"));
                    // A done packet may precede the carrier and transport updates.
                    if (leaving && !gone && phase.isMovement()) return receipt;
                    boolean arrived = gone ? leaving : !leaving && receipt.flightEnd() != null
                          && craft.getPosition().equals(new Coords(receipt.flightEnd().x(), receipt.flightEnd().y()))
                          && craft.getFacing() == receipt.facing();
                    return new Receipt(command, arrived ? "completed" : "interrupted", revision, receipt.facing());
                }
                if (command.impactTarget() != null) {
                    var mover = getGame().getEntity(command.unit());
                    if (mover != null && mover.getDisplacementAttack() != null
                          && mover.getDisplacementAttack().getTargetId() == command.impactTarget()) {
                        return new Receipt(command, "completed", revision, mover.getFacing());
                    }
                }
                if ((command.maneuver() == MoveStepType.FLEE || command.maneuver() == MoveStepType.EJECT)
                      && getGame().getEntity(command.unit()) == null) {
                    return new Receipt(command, "completed", revision, receipt.facing());
                }
                if (supportManager != null) {
                    var stopped = units.stream().filter(unit -> unit.id() == command.unit()
                          && supportManager.mineInterruptedAt(unit.id(), unit.x(), unit.y())).findFirst();
                    if (stopped.isPresent()) return new Receipt(command, "interrupted", revision, stopped.get().facing());
                }
                return units.stream().filter(unit -> unit.id() == command.unit()
                      && unit.x() == command.x() && unit.y() == command.y() && unit.facing() == receipt.facing()
                      && (!(command.standStill() || command.posture() != null || command.elevation() != null
                            || command.transport() != null || command.carefulEntry() || command.unjam() || command.maneuver() != null || command.convertTo() != null || command.handling() != null) || !unit.movable())).findAny()
                      .map(unit -> new Receipt(command, "completed", revision, receipt.facing())).orElse(receipt);
            });
        }
    }

    private List<megamek.common.equipment.Transporter> flightSlots(Entity carrier) {
        var slots = new ArrayList<megamek.common.equipment.Transporter>(carrier.getFighterBays());
        if (getBoard().isSpace()) slots.addAll(carrier.getDockingCollars());
        return slots;
    }

    private List<EmbarkOption> bayPassengers(Entity carrier) {
        if (!carrier.isAero() || flightSlots(carrier).isEmpty()) return List.of();
        return getEntitiesVector().stream().filter(unit -> unit != carrier && unit.isAero() && !unit.isDestroyed()
              && unit.getPosition() == null && unit.getOwnerId() == carrier.getOwnerId() && unit.getTransportId() == Entity.NONE
              && unit.shouldDeploy(getGame().getRoundCount()) && carrier.canLoad(unit, false)
              && flightSlots(carrier).stream().anyMatch(bay -> bay.canLoad(unit)))
              .map(unit -> new EmbarkOption(unit.getId(), unit.getShortName() + " #" + unit.getId(), 1)).toList();
    }

    private boolean canEmbarkFlight(Entity carrier, List<Integer> selected) {
        var allowed = bayPassengers(carrier).stream().map(EmbarkOption::unit).collect(java.util.stream.Collectors.toSet());
        var bays = flightSlots(carrier);
        int[] capacity = bays.stream().mapToInt(bay -> (int) bay.getUnused()).toArray();
        for (Integer id : selected) {
            if (id == null || !allowed.remove(id)) return false;
            var passenger = getGame().getEntity(id);
            int i = 0;
            while (i < capacity.length && (capacity[i] == 0 || !bays.get(i).canLoad(passenger))) i++;
            if (i == capacity.length) return false;
            capacity[i]--;
        }
        return true;
    }

    private String spriteUrl(Entity unit) {
        return hosted ? "/room-sprite/" + unit.getId()
              : remoteAddress != null ? "/remote-sprite/" + unit.getId()
              : catalogSprites.containsKey(unit.getId()) ? "/catalog-sprite/" + catalogSprites.get(unit.getId()) + paintQuery(unit)
              : unit instanceof BattlefieldSupportAsset ? null : "/wolverine.png";
    }

    private List<DeploymentUnit> deployableUnits(Board board, GameTurn turn) {
        if (!getGame().getPhase().isDeployment() || !isMyTurn() || turn == null) {
            return List.of();
        }
        return getEntitiesVector().stream()
              .filter(unit -> turn.isValidEntity(unit, getGame()) && unit.shouldDeploy(getGame().getRoundCount()))
              .map(unit -> {
                  var zone = new ArrayList<PathHex>();
                  for (int x = 0; x < board.getWidth(); x++) {
                      for (int y = 0; y < board.getHeight(); y++) {
                          if (canDeployAt(board, unit, new Coords(x, y))) {
                              zone.add(new PathHex(x, y));
                          }
                      }
                  }
                  var aircraft = bayPassengers(unit);
                  int capacity = !aircraft.isEmpty() ? flightSlots(unit).stream().mapToInt(b -> (int) b.getUnused()).sum()
                        : supportManager == null ? 0 : ManagedGame.assetCapacity(unit);
                  return new DeploymentUnit(unit.getId(), unit.getShortName(), unit.getFacing(), zone, unit instanceof BattlefieldSupportAsset,
                        capacity, !aircraft.isEmpty() ? aircraft : capacity == 0 ? List.of() : supportManager.embarkChoices(unit.getId()), spriteUrl(unit));
              }).toList();
    }

    private static boolean supportVtol(Entity unit) {
        return unit instanceof BattlefieldSupportAsset && unit.getMovementMode() == EntityMovementMode.VTOL;
    }

    private static int supportVtolClearance(Hex hex) {
        return Math.max(0, hex.ceiling() - hex.getLevel()) + 1;
    }

    private static boolean turretMount(Board board, Entity unit, Coords coords) {
        var hex = board.getHex(coords);
        return unit instanceof BattlefieldSupportAsset asset && asset.getAssetType() == BFSAssetType.EMPLACEMENT
              && urbanMarker(hex, "turret") && hex.containsTerrain(Terrains.BUILDING)
              && hex.terrainLevel(Terrains.BLDG_ELEV) > 0;
    }

    static int supportDeploymentElevation(Board board, Entity unit, Coords hex) {
        if (turretMount(board, unit, hex)) return board.getHex(hex).terrainLevel(Terrains.BLDG_ELEV);
        var tile = board.getHex(hex);
        if (unit.isAero()) return unit.getAltitude();
        if (unit instanceof Mek && tile.containsTerrain(Terrains.WATER) && !tile.containsTerrain(Terrains.ICE)
              && !tile.containsTerrain(Terrains.BRIDGE) && !unit.isAirborne()) {
            return tile.floor() - tile.getLevel();
        }
        return supportVtol(unit) ? supportVtolClearance(tile) : 0;
    }

    private static boolean hasSupportTrailer(Entity unit) {
        return unit instanceof BattlefieldSupportAsset
              && Set.of("LT-MOB-25", "LT-MOB-25F").contains(unit.getModel().strip().toUpperCase(Locale.ROOT));
    }

    private static PathHex trailerHex(Entity unit, Coords position, int facing) {
        if (!hasSupportTrailer(unit) || unit.isDestroyed() || position == null) return null;
        var secondary = supportTrailerFootprint(BoardLocation.of(position, unit.getBoardId()), facing).getLast().coords();
        return new PathHex(secondary.getX(), secondary.getY());
    }

    private static boolean footprintEndpoint(megamek.common.game.Game game, Board board, Entity unit,
                                              Coords position, int facing, int elevation) {
        var endpoint = new PathHex(position.getX(), position.getY());
        var trailer = trailerHex(unit, position, facing);
        var others = game.getEntitiesVector().stream().filter(other -> other.getId() != unit.getId() && other.isDeployed()
              && !other.isDestroyed() && other.getBoardId() == board.getBoardId() && other.getPosition() != null
              && other.getElevation() == elevation).toList();
        if (!(unit instanceof Infantry) && !supportInfantryTarget(unit) && others.stream()
              .anyMatch(other -> endpoint.equals(trailerHex(other, other.getPosition(), other.getFacing())))) return false;
        if (trailer == null) return true;
        var second = new Coords(trailer.x(), trailer.y());
        return board.contains(second) && board.getHex(second).getLevel() == board.getHex(position).getLevel()
              && supportGroundEntry(unit.getMovementMode(), board.getHex(second), false, false)
              && !unit.isLocationProhibited(second, board.getBoardId(), elevation)
              && Compute.stackingViolation(game, unit, elevation, second, board.getBoardId(), null, unit.climbMode(), false) == null
              && others.stream().noneMatch(other -> trailer.equals(trailerHex(other, other.getPosition(), other.getFacing()))
                    || second.equals(other.getPosition()) && !(other instanceof Infantry) && !supportInfantryTarget(other));
    }

    private boolean canDeployAt(Board board, Entity unit, Coords hex) {
        if (!board.contains(hex)) return false;
        boolean mount = supportManager != null && supportManager.defenderMount(board, unit, hex);
        return (mount || board.isLegalDeployment(hex, unit)) && (mount || !unit.isLocationProhibited(hex))
              && (!(unit instanceof BattlefieldSupportAsset asset) || asset.getAssetType() != BFSAssetType.EMPLACEMENT
                    || supportManager != null && supportManager.allowedEmplacement(unit.getOwnerId(), board.getBoardId(), hex))
              && Compute.stackingViolation(getGame(), unit, supportDeploymentElevation(board, unit, hex), hex, board.getBoardId(), null, unit.climbMode(), false) == null
              && java.util.stream.IntStream.range(0, hasSupportTrailer(unit) ? 6 : 1).anyMatch(facing ->
                    footprintEndpoint(getGame(), board, unit, hex, facing, supportDeploymentElevation(board, unit, hex)));
    }

    private Reply submitDeployment(DeploymentOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || order.id() == null
              || !order.id().matches("[0-9a-f-]{36}") || order.facing() < 0 || order.facing() > 5) {
            return error(400, "Invalid deployment order or expired game.");
        }
        var prior = deploymentOrders.get(order.id());
        if (prior != null) {
            return prior.equals(order) ? new Reply(200, prior)
                  : error(409, "This submission ID already identifies another deployment.");
        }
        if (!isConnected() || snapshot == null || !getGame().getPhase().isDeployment()
              || snapshot.deployments().stream().noneMatch(unit -> unit.id() == order.unit())
              || pendingDeployments.contains(order.unit())) {
            return error(409, "This unit cannot deploy on the current turn.");
        }
        if (supportManager != null) {
            var mine = supportManager.mineInventory(getLocalPlayerNumber());
            if (mine != null && mine.setupRequired()) return error(409, "Place your minefield before deploying.");
        }
        if (supportManager != null && supportManager.needsArtillerySetup(getLocalPlayerNumber())) {
            return error(409, "Predesignate five artillery hexes before deploying.");
        }
        if (supportManager != null && (supportManager.hostedArtillerySetupPending() || supportManager.mineSetupPending())) {
            return error(409, "Wait for support setup before deploying.");
        }
        var unit = getGame().getEntity(order.unit());
        var hex = new Coords(order.x(), order.y());
        if (!canDeployAt(getBoard(), unit, hex) || !footprintEndpoint(getGame(), getBoard(), unit, hex, order.facing(),
              supportDeploymentElevation(getBoard(), unit, hex))) {
            return error(400, "Choose a legal hex in the unit's deployment zone.");
        }
        var passengers = new ArrayList<Entity>();
        if (!order.passengers().isEmpty()) {
            if (unit.isAero() ? !canEmbarkFlight(unit, order.passengers()) : supportManager == null || !supportManager.canStartEmbarked(unit.getId(), order.passengers())) {
                return error(400, "Choose eligible undeployed passengers within the carrier's capacity.");
            }
            for (int id : order.passengers()) {
                var passenger = getGame().getEntity(id);
                if (passenger == null) return error(400, "An embarked unit is unavailable.");
                passengers.add(passenger);
            }
        }
        deploymentOrders.put(order.id(), order);
        pendingDeployments.add(order.unit());
        deploy(order.unit(), hex, getBoard().getBoardId(), order.facing(), supportDeploymentElevation(getBoard(), unit, hex), passengers, false);
        var timer = new javax.swing.Timer(6000, event -> {
            pendingDeployments.remove(order.unit());
            if (!unit.isDeployed() && getGame().getPhase().isDeployment()) {
                deploymentOrders.remove(order.id());
            }
        });
        timer.setRepeats(false);
        timer.start();
        return new Reply(202, order);
    }

    private static List<LocationStatus> locationStatus(Entity unit, boolean includeCriticals) {
        var locations = new ArrayList<LocationStatus>(unit.locations());
        for (int index = 0; index < unit.locations(); index++) {
            var front = armorValue(unit.getArmor(index), unit.getOArmor(index));
            var rear = unit.hasRearArmor(index)
                  ? armorValue(unit.getArmor(index, true), unit.getOArmor(index, true)) : null;
            var structure = armorValue(unit.getInternal(index), unit.getOInternal(index));
            if (front != null || rear != null || structure != null) {
                locations.add(new LocationStatus(unit.getLocationAbbr(index), unit.getLocationName(index), front,
                      rear, structure, unit.isLocationTrulyDestroyed(index) || unit.isLocationBlownOff(index),
                      includeCriticals && unit instanceof Mek mek ? criticalStatus(mek, index) : List.of()));
            }
        }
        return locations;
    }

    private static List<CriticalStatus> criticalStatus(Mek mek, int location) {
        var slots = new ArrayList<CriticalStatus>();
        for (int index = 0; index < mek.getNumberOfCriticalSlots(location); index++) {
            var slot = mek.getCritical(location, index);
            if (slot == null) {
                slots.add(new CriticalStatus(index + 1, null, List.of(), List.of()));
                continue;
            }
            var ammo = new ArrayList<CriticalAmmo>(2);
            String name;
            if (slot.getType() == CriticalSlot.TYPE_SYSTEM) {
                name = mek.getSystemName(slot.getIndex());
            } else {
                name = slot.getMount().getName();
                if (slot.getMount() instanceof AmmoMounted bin) ammo.add(criticalAmmo(bin));
                if (slot.getMount2() != null) {
                    name += " / " + slot.getMount2().getName();
                    if (slot.getMount2() instanceof AmmoMounted bin) ammo.add(criticalAmmo(bin));
                }
            }
            var damage = new ArrayList<String>();
            if (slot.isMissing()) damage.add("Missing");
            if (slot.isDestroyed()) damage.add("Destroyed");
            if (slot.isBreached()) damage.add("Breached");
            if (slot.isHit() && !slot.isDestroyed() && !slot.isMissing()) damage.add("Hit");
            slots.add(new CriticalStatus(index + 1, name, damage, ammo));
        }
        return slots;
    }

    private static boolean coreUrbanBoard(ManagedGame manager, Board board) {
        return board.getBuildings().hasMoreElements() && OptionsConstants.RULES_CORE.equals(
              manager.getGame().getOptions().stringOption(OptionsConstants.RULES_SYSTEM));
    }

    private boolean totalWarfareRules() {
        return OptionsConstants.RULES_TW.equals(getGame().getOptions().stringOption(OptionsConstants.RULES_SYSTEM));
    }

    private boolean canDump(Entity unit, AmmoMounted ammo) {
        var phase = getGame().getPhase();
        if (!totalWarfareRules() || phase.isDeployment() || phase.isMovement()
              || phase.isVictory() || !unit.isActive() || ammo.isDumping() || ammo.getUsableShotsLeft() <= 0
              || ammo.getType().hasInstantModeSwitch()
              || getGame().getRoundCount() < getGame().getOptions().intOption(OptionsConstants.BASE_DUMPING_FROM_ROUND)) {
            return false;
        }
        if (unit instanceof Mek) {
            return unit.getLocationStatus(Mek.LOC_CENTER_TORSO) <= ILocationExposureStatus.NORMAL
                  && unit.getExteriorUnitAt(Mek.LOC_CENTER_TORSO, true) == null
                  && unit.getExteriorUnitAt(Mek.LOC_LEFT_TORSO, true) == null
                  && unit.getExteriorUnitAt(Mek.LOC_RIGHT_TORSO, true) == null;
        }
        return !(unit instanceof Tank) || unit instanceof GunEmplacement
              || unit.getLocationStatus(Tank.LOC_REAR) <= ILocationExposureStatus.NORMAL;
    }

    private boolean supportedEquipment(MiscType type) {
        return type.hasFlag(MiscType.F_MASC) || type.hasFlag(MiscType.F_SHIELD) || type.isVibroblade()
              || type.hasFlag(MiscTypeFlag.S_RETRACTABLE_BLADE) || type.hasFlag(MiscType.F_PPC_CAPACITOR)
              || type.hasFlag(MiscType.F_RADICAL_HEATSINK) || type.hasFlag(MiscType.F_ECM)
              || type.hasFlag(MiscType.F_COMMUNICATIONS) || type.hasFlag(MiscType.F_COMMAND_CONSOLE)
              || type.hasFlag(MiscType.F_C3I) || type.hasFlag(MiscType.F_NOVA) || type.hasFlag(MiscType.F_NAVAL_C3)
              || type.hasFlag(MiscType.F_C3S) || type.hasFlag(MiscType.F_C3SBS);
    }

    private EquipmentModes equipmentModes(Entity unit, Mounted<?> mount, MiscType type) {
        var phase = getGame().getPhase();
        boolean enabled = !phase.isVictory() && !mount.isInoperable() && !mount.isDumping()
              && unit.isActive() && mount.isModeSwitchable();
        if (type.hasFlag(MiscType.F_SHIELD)) {
            enabled &= !totalWarfareRules() || phase.isFiring();
        }
        if (type.hasFlag(MiscType.F_RADICAL_HEATSINK)) {
            enabled &= phase.isFiring() && unit.hasWorkingRadicalHS() && !unit.hasDamagedRHS();
        }
        if (type.isVibroblade()) enabled &= phase.isPhysical();
        if (type.hasFlag(MiscTypeFlag.S_RETRACTABLE_BLADE)) enabled &= phase.isMovement();
        if (waitingMove != null && waitingMove.command().unit() == unit.getId()) enabled = false;
        var choices = new ArrayList<ModeChoice>();
        Integer pending = null;
        for (int index = 0; index < mount.getModesCount(); index++) {
            var mode = mount.getMode(index);
            if (mode.equals(mount.pendingMode())) pending = index;
            if (index == 1 && type.hasFlag(MiscType.F_PPC_CAPACITOR) && mount.getLinked() != null
                  && mount.getLinked().isUsedThisRound()) continue;
            choices.add(new ModeChoice(index, mode.getActionName(type), mount.canInstantSwitch(index)));
        }
        return new EquipmentModes(unit.getEquipmentNum(mount), mount.getName(), mountLocation(unit, mount),
              mount.curMode().getStateName(type), pending, choices, enabled);
    }

    private static String mountLocation(Entity unit, Mounted<?> mount) {
        int location = mount.getLocation();
        return location >= 0 && location < unit.locations() ? unit.getLocationAbbr(location) : "";
    }

    private enum PeerSystem {
        C3I("C3i", Entity.MAX_C3i_NODES), NOVA("Nova CEWS", Entity.MAX_NOVA_CEWS_NODES), NAVAL("Naval C3", Entity.MAX_C3i_NODES);
        final String label;
        final int capacity;
        PeerSystem(String label, int capacity) { this.label = label; this.capacity = capacity; }
        static PeerSystem of(Entity e) {
            return e.hasNovaCEWS() ? NOVA : e.hasC3i() ? C3I : e.hasNavalC3() ? NAVAL : null;
        }
        String key(int player, int number) {
            return (this == NOVA ? "C3Nova" : this == NAVAL ? "NC3" : "C3i") + ".TTC." + player + "." + number;
        }
    }

    private record NetworkPanel(String name, int number, int capacity, List<String> members, boolean editable) {}

    private static void assignPeer(Entity unit, int number, Collection<Entity> units) {
        var system = PeerSystem.of(unit);
        if (system == null || number < 0 || number > 12) throw new IllegalArgumentException("Invalid network assignment.");
        if (number == 0) {
            unit.setC3NetIdSelf();
            if (system == PeerSystem.NOVA) unit.setC3NetId(unit.getOriginalNovaC3NetId());
            return;
        }
        var key = system.key(unit.getOwnerId(), number);
        long count = units.stream().filter(e -> e != unit && e.getOwnerId() == unit.getOwnerId()
              && !e.isDestroyed() && key.equals(e.getC3NetId())).count();
        if (count >= system.capacity) throw new IllegalArgumentException(system.label + " network is full.");
        unit.setC3NetId(key);
    }

    private static void configurePeers(List<RosterUnit> rows, List<Entity> force) {
        // Resolve roster indexes only after every native ID is assigned. Build roots before their children.
        for (int i = 0; i < rows.size(); i++) {
            Integer parent = rows.get(i).master();
            if (parent == null) continue;
            var unit = force.get(i);
            if (!unit.hasC3() || parent < 0 || parent >= force.size() || !force.get(parent).hasC3M()) {
                throw new IllegalArgumentException("Select a C3 master in this roster.");
            }
            if (parent == i) unit.setC3Master(unit, true);
        }
        for (boolean masters : new boolean[]{true, false}) {
            for (int i = 0; i < rows.size(); i++) {
                Integer parent = rows.get(i).master();
                var unit = force.get(i);
                if (parent == null || parent == i || unit.hasC3M() != masters) continue;
                var master = force.get(parent);
                boolean company = parent.equals(rows.get(parent).master());
                if (masters && !company && rows.get(parent).master() != null
                      || masters && company && master.calculateFreeC3MNodes() <= 0
                      || (!masters || !company) && master.calculateFreeC3Nodes() <= 0) {
                    throw new IllegalArgumentException("The C3 hierarchy exceeds the available master slots.");
                }
                unit.setC3Master(master, true);
                if (unit.getC3Master() != master) throw new IllegalArgumentException("Invalid C3 master link.");
            }
        }
        for (var unit : force) {
            if (unit.hasC3() && unit.getGame().getC3NetworkMembers(unit).size() > Entity.MAX_C3_NODES) {
                throw new IllegalArgumentException("The C3 network is too large.");
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            var unit = force.get(i);
            int number = rows.get(i).network();
            if (number != 0 || PeerSystem.of(unit) != null) assignPeer(unit, number, force);
        }
    }

    private static boolean peerWindow(GamePhase phase) {
        return phase.isInitiativeReport() || phase.isPremovement() || phase.isDeployment();
    }

    private NetworkPanel networkPanel(Entity unit) {
        var system = PeerSystem.of(unit);
        if (system == null) {
            if (!unit.hasC3()) return null;
            var master = unit.getC3Master();
            String label = master == unit ? "C3 company master" : unit.hasC3M() ? "C3 master" : "C3 slave";
            if (master != null && master != unit) label += " to #" + master.getId();
            var members = getGame().getC3NetworkMembers(unit).stream().filter(e -> e.getOwnerId() == unit.getOwnerId())
                  .map(e -> e.getShortName() + " #" + e.getId()).toList();
            return new NetworkPanel(label, -1, Entity.MAX_C3_NODES, members, false);
        }
        String key = unit.getC3NetId();
        int number = 0;
        for (int n = 1; n <= 12; n++) if (system.key(unit.getOwnerId(), n).equals(key)) number = n;
        var members = getEntitiesVector().stream().filter(e -> e.getOwnerId() == unit.getOwnerId()
              && !e.isDestroyed() && key != null && key.equals(e.getC3NetId()))
              .map(e -> e.getShortName() + " #" + e.getId()).toList();
        var phase = getGame().getPhase();
        return new NetworkPanel(system.label, number, system.capacity, members, localMatch != null
              && system != PeerSystem.NAVAL && unit.isActive() && peerWindow(phase) && !acknowledgedReports.contains(phase));
    }

    private Reply changePeer(EquipmentOrder order, Entity unit) {
        var panel = networkPanel(unit);
        if (panel == null || !panel.editable() || order.sensor() != null || order.dump() != null || order.mode() != null
              || order.round() == null || order.round() != getGame().getRoundCount() || order.phase() != getGame().getPhase()) {
            return error(409, "Network changes are available before movement.");
        }
        synchronized (localMatch) {
            var game = localMatch.getGame();
            var authoritative = game.getEntity(unit.getId());
            if (authoritative == null || authoritative.getOwnerId() != getLocalPlayerNumber()
                  || !authoritative.isActive() || game.getPhase() != order.phase() || game.getRoundCount() != order.round()
                  || PeerSystem.of(authoritative) != PeerSystem.of(unit)) return error(409, "The network window has closed.");
            try {
                assignPeer(authoritative, order.network(), game.getEntitiesVector());
            } catch (IllegalArgumentException invalid) {
                return error(400, invalid.getMessage());
            }
            // The initiative report follows MegaMek's new-round switch. Apply to this round before movement.
            if (authoritative.hasNovaCEWS()) {
                authoritative.setNewRoundNovaNetworkString(authoritative.getC3NetId());
                authoritative.newRoundNovaNetSwitch();
            }
            unit.setC3NetId(authoritative.getC3NetId());
            localMatch.entityUpdate(authoritative.getId());
        }
        refresh();
        return new Reply(200, Map.of("revision", revision, "status", advancedStatus(unit)));
    }

    private SensorPanel sensors(Entity unit) {
        if (!getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_TAC_OPS_SENSORS)
              || unit.getSensors().isEmpty()) return null;
        var choices = new ArrayList<SensorChoice>();
        int next = -1;
        for (int i = 0; i < unit.getSensors().size(); i++) {
            var sensor = unit.getSensors().get(i);
            choices.add(new SensorChoice(i, sensor.getDisplayName(), !sensor.isBAP() || unit.hasBAP(false)));
            if (unit.getNextSensor() != null && unit.getNextSensor().type() == sensor.type()) next = i;
        }
        var current = unit.getActiveSensor();
        return new SensorPanel(current == null ? "None" : current.getDisplayName(), next, choices,
              unit.isActive() && !getGame().getPhase().isVictory() && unit.getPosition() != null);
    }

    private AdvancedStatus advancedStatus(Entity unit) {
        var panel = sensors(unit);
        var network = networkPanel(unit);
        boolean canManageAmmo = unit instanceof Mek || unit instanceof Tank;
        var ammo = unit.getAmmo().stream().filter(bin -> canManageAmmo && bin.getLocation() >= 0
                    && !bin.getType().hasInstantModeSwitch())
              .map(bin -> new DumpBin(unit.getEquipmentNum(bin), bin.getName(), mountLocation(unit, bin),
                    bin.getBaseShotsLeft(), bin.isPendingDump(), bin.isDumping(), canDump(unit, bin))).toList();
        var equipment = new ArrayList<EquipmentModes>();
        for (var mount : unit.getMisc()) {
            if (mount.getModesCount() > 1 && supportedEquipment(mount.getType())) {
                equipment.add(equipmentModes(unit, mount, mount.getType()));
            }
        }
        return ammo.isEmpty() && equipment.isEmpty() && panel == null && network == null ? null : new AdvancedStatus(ammo, equipment, canManageAmmo && totalWarfareRules(), panel, network);
    }

    private Reply configureEquipment(EquipmentOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || !isConnected()) {
            return error(409, "This equipment order is for an inactive game.");
        }
        var unit = getGame().getEntity(order.unit());
        if (unit == null || unit.getOwnerId() != getLocalPlayerNumber() || unit.getPosition() == null
              || (order.dump() != null && !(unit instanceof Mek || unit instanceof Tank))) {
            return error(403, "Select your own deployed unit.");
        }
        if (order.network() != null) return changePeer(order, unit);
        if (order.sensor() != null) {
            var panel = sensors(unit);
            if (order.mode() != null || order.dump() != null || panel == null || !panel.enabled()
                  || panel.choices().stream().noneMatch(c -> c.available() && c.id() == order.sensor())) {
                return error(409, "That sensor is unavailable.");
            }
            unit.setNextSensor(unit.getSensors().get(order.sensor()));
            unit.setCustomSensorChoice(true);
            sendSensorChange(unit.getId(), order.sensor());
            refresh();
            return new Reply(200, Map.of("revision", revision, "status", advancedStatus(unit)));
        }
        var mount = unit.getEquipment(order.equipment());
        if (order.dump() != null && order.mode() == null && mount instanceof AmmoMounted ammo
              && ammo.getLocation() >= 0 && canDump(unit, ammo)) {
            if (ammo.isPendingDump() != order.dump()) {
                ammo.setPendingDump(order.dump());
                sendModeChange(unit.getId(), order.equipment(), order.dump() ? -1 : 0);
            }
        } else if (order.dump() == null && order.mode() != null && mount != null
              && mount.getType() instanceof MiscType type && mount.getModesCount() > 1 && supportedEquipment(type)) {
            var equipment = equipmentModes(unit, mount, type);
            if (!equipment.enabled() || equipment.choices().stream().noneMatch(choice -> choice.id() == order.mode())) {
                return error(409, "That equipment mode is unavailable in the current state.");
            }
            mount.setMode(order.mode());
            sendModeChange(unit.getId(), order.equipment(), order.mode());
        } else {
            return error(409, "That equipment order is unavailable in the current state.");
        }
        refresh();
        return new Reply(200, Map.of("revision", revision, "status", advancedStatus(unit)));
    }

    private static CriticalAmmo criticalAmmo(AmmoMounted bin) {
        int capacity = bin.getOriginalShots() > 0 ? bin.getOriginalShots() : bin.getType().getShots();
        return new CriticalAmmo(bin.getName(), bin.getBaseShotsLeft(), capacity, bin.getUsableShotsLeft());
    }

    private static ArmorValue armorValue(int current, int original) {
        return current == IArmorState.ARMOR_NA || original == IArmorState.ARMOR_NA
              ? null : new ArmorValue(Math.max(0, current), Math.max(0, original));
    }

    private List<ArcHex> firingArcs(Entity unit, Board board) {
        var weapons = unit.getWeaponList().stream().filter(mount -> mount.canFire())
              .map(unit::getEquipmentNum).toList();
        var arcs = new ArrayList<ArcHex>();
        var origin = unit.getPosition();
        for (int x = 0; x < board.getWidth(); x++) {
            for (int y = 0; y < board.getHeight(); y++) {
                var hex = new Coords(x, y);
                if (hex.equals(origin)) {
                    continue;
                }
                boolean front = ComputeArc.isInArc(origin, unit.getSecondaryFacing(), hex, Compute.ARC_FORWARD);
                var target = new HexTarget(hex, board, Targetable.TYPE_HEX_CLEAR);
                var inArc = weapons.stream()
                      .filter(weapon -> ComputeArc.isInArc(getGame(), unit.getId(), weapon, target)).toList();
                if (front || !inArc.isEmpty()) {
                    arcs.add(new ArcHex(x, y, front, inArc));
                }
            }
        }
        return arcs;
    }

    private void captureOutcome() {
        outcome = matchOutcome(getGame(), getLocalPlayer(), phaseReport == null ? "" : plainReport(phaseReport));
    }

    private static MatchOutcome matchOutcome(megamek.common.game.Game game, Player local, String report) {
        int winner = game.getVictoryPlayerId();
        int team = game.getVictoryTeam();
        var winners = game.getPlayersList().stream()
              .filter(player -> player.getId() == winner || team > Player.TEAM_NONE && player.getTeam() == team)
              .map(Player::getName).toList();
        boolean won = local != null && (local.getId() == winner || team > Player.TEAM_NONE && local.getTeam() == team);
        String result = winner == Player.PLAYER_NONE && team <= Player.TEAM_NONE ? "draw"
              : local == null || local.isObserver() ? "observer" : won ? "victory" : "defeat";
        var units = new ArrayList<FinalUnit>();
        game.getEntitiesVector().forEach(unit -> units.add(finalUnit(unit, liveUnitStatus(unit))));
        game.getOutOfGameEntitiesVector().forEach(unit -> units.add(finalUnit(unit, switch (unit.getRemovalCondition()) {
            case IEntityRemovalConditions.REMOVE_IN_RETREAT, IEntityRemovalConditions.REMOVE_PUSHED -> "Retreated";
            case IEntityRemovalConditions.REMOVE_CAPTURED -> "Captured";
            case IEntityRemovalConditions.REMOVE_SALVAGEABLE, IEntityRemovalConditions.REMOVE_DEVASTATED -> "Destroyed";
            case IEntityRemovalConditions.REMOVE_EJECTED -> "Abandoned";
            case IEntityRemovalConditions.REMOVE_NEVER_JOINED -> "Did not deploy";
            default -> unit.isDestroyed() || unit.isDoomed() ? "Destroyed" : "Removed";
        })));
        return new MatchOutcome(result, winners, List.copyOf(units), report);
    }

    private static String liveUnitStatus(Entity unit) {
        if (unit.isDestroyed() || unit.isDoomed()) return "Destroyed";
        return unit.isDeployed() ? "Survived" : "Did not deploy";
    }

    private static FinalUnit finalUnit(Entity unit, String status) {
        var owner = unit.getOwner();
        return new FinalUnit(unit.getShortName(), owner == null ? "Unknown player" : owner.getName(), status);
    }

    private Reply state() {
        if (outcome != null && victoryPhaseReached) {
            var result = new LinkedHashMap<String, Object>();
            result.put("gameId", gameId);
            result.put("victory", outcome);
            result.put("canResetSolo", soloServer != null);
            if (remoteAddress != null) result.put("remoteAddress", remoteAddress);
            return new Reply(200, result);
        }
        if (remoteAddress != null && (!isConnected() || getGame().getPhase().isLounge()
              || snapshot == null || snapshot.units().isEmpty() && snapshot.deployments().isEmpty()
                    && !snapshot.canPass() && snapshot.decision() == null)) {
            return new Reply(200, Map.of("remoteWaiting", true, "remoteAddress", remoteAddress,
                  "connected", isConnected(), "player", getName(), "phase", getGame().getPhase().name(),
                  "players", isConnected() ? getGame().getPlayersList().stream().map(Player::getName).toList() : List.of()));
        }
        if (!isConnected() || snapshot == null || hosted && getGame().getPhase().isLounge()
              || !hosted && snapshot.units().isEmpty() && snapshot.deployments().isEmpty()
                    && !snapshot.canPass() && snapshot.decision() == null) {
            return error(503, "Waiting for the MegaMek player connection.");
        }
        var visibleUnits = new HashSet<Integer>();
        snapshot.units().forEach(unit -> visibleUnits.add(unit.id()));
        var lines = getGame().getPhase().isFiring() || getGame().getPhase().isFiringReport()
              ? confirmedAttacks.entrySet().stream()
                    .filter(attack -> visibleUnits.contains(attack.getKey().unit())
                          && visibleUnits.contains(attack.getKey().target()))
                    .map(attack -> new FiringLine(attack.getKey().unit(), attack.getKey().target(),
                          attack.getValue().size())).toList()
              : List.of();
        var response = new LinkedHashMap<String, Object>(Map.of("gameId", gameId, "revision", revision,
              "snapshot", snapshot, "actions", receipts, "firingReport", firingReport, "firingLines", lines,
              "physicalReport", physicalReport, "phaseReports", phaseReports));
        if (remoteAddress != null) response.put("remoteAddress", remoteAddress);
        response.put("terrainArt", "/api/board-art?game=" + gameId + "&version=" + terrainVersion);
        response.put("autoMovement", true);
        if (!twistOrders.isEmpty()) {
            var planned = new LinkedHashMap<Integer, Integer>();
            for (var unit : snapshot.units()) {
                var receipt = receipts.get(twistOrders.get(unit.id()));
                if (receipt == null || !"completed".equals(receipt.status()) || unit.facing() != receipt.facing()
                      || firedThisRound.contains(unit.id()) || physicalThisRound.contains(unit.id())) continue;
                int dir = Math.floorMod(unit.facing() + receipt.command().torsoOffset(), 6);
                if ((unit.mekFire() != null && unit.mekFire().facings().contains(dir))
                      || (unit.physicalControls() != null && unit.physicalControls().facings().contains(dir))) {
                    planned.put(unit.id(), dir);
                }
            }
            response.put("plannedTwists", planned);
        }
        if (supportManager == null) {
            var tag = mountedTagOptions();
            if (!tag.isEmpty()) response.put("assetTag", tag);
        }
        var travel = new LinkedHashMap<Integer, UnitTravel>();
        for (var unit : snapshot.units()) {
            var route = unitTravel.get(unit.id());
            if (route == null) continue;
            var destination = route.steps().getLast();
            if (destination.x() == unit.x() && destination.y() == unit.y() && destination.facing() == unit.facing()) {
                travel.put(unit.id(), route);
            }
        }
        unitTravel.keySet().retainAll(visibleUnits);
        if (!travel.isEmpty()) response.put("unitTravel", travel);
        if (supportManager != null) {
            var mine = supportManager.mineInventory(getLocalPlayerNumber());
            if (mine != null) {
                response.put("minefield", mine);
                response.put("minefields", supportManager.mineInventories(getLocalPlayerNumber()));
            }
            if (supportManager.mineSetupPending()) response.put("mineSetupPending", true);
            var detected = supportManager.detectedMinefields(getLocalPlayerNumber());
            if (!detected.isEmpty()) response.put("detectedMinefields", detected);
            var displacement = supportManager.displacementChoice(getLocalPlayerNumber());
            if (displacement != null) response.put("displacement", displacement);
            var popups = supportManager.popupViews(getLocalPlayerNumber());
            if (!popups.isEmpty()) response.put("popups", popups);
            var popupContacts = supportManager.popupContacts(getLocalPlayerNumber());
            if (!popupContacts.isEmpty()) response.put("popupContacts", popupContacts);
            var clear = snapshot.units().stream().filter(unit -> canFire(unit.id()))
                  .flatMap(unit -> supportManager.mineClearChoices(getLocalPlayerNumber(), getGame().getEntity(unit.id())).stream())
                  .toList();
            if (!clear.isEmpty()) response.put("mineClear", clear);
            var guns = snapshot.units().stream().filter(unit -> canFire(unit.id()))
                  .flatMap(unit -> supportManager.assetHexOptions(getGame().getEntity(unit.id())).stream()).toList();
            if (!guns.isEmpty()) response.put("assetArtillery", guns);
            if (snapshot.phase().equals(GamePhase.FIRING.name()) && supportManager.hasIndirectAssets(getLocalPlayerNumber())) {
                response.put("indirectSpotting", true);
            }
            var strafe = supportManager.strafeInventory(getLocalPlayerNumber());
            if (strafe != null) response.put("strafing", strafe);
            if (supportManager.hostedArtillerySetupPending()) response.put("artillerySetupPending", true);
            var cards = supportManager.artilleryCards(getLocalPlayerNumber());
            if (!cards.isEmpty()) {
                response.put("artillery", cards.stream().filter(ArtilleryInventory::setupRequired).findFirst()
                      .orElseGet(() -> cards.stream().filter(ArtilleryInventory::canDeclare).findFirst().orElse(cards.getFirst())));
                if (cards.size() > 1) response.put("artilleryCards", cards);
                if (cards.stream().anyMatch(ArtilleryInventory::setupRequired)) {
                    response.put("artilleryGrid", supportManager.artilleryGrid);
                }
            }
            var spotters = supportManager.artillerySpotters(getLocalPlayerNumber());
            if (!spotters.isEmpty()) response.put("artillerySpotters", spotters);
            var tag = new ArrayList<>(supportManager.assetTagOptions(getLocalPlayerNumber(), visibleUnits));
            tag.addAll(mountedTagOptions());
            if (!tag.isEmpty()) response.put("assetTag", tag);
            if (supportManager.assetTagBlocksFire()) response.put("assetTagPending", true);
            var cover = supportManager.airCoverInventory(getLocalPlayerNumber());
            if (cover != null) response.put("airCover", cover);
            var aerospace = supportManager.hostedAerospace(getLocalPlayerNumber(), visibleUnits);
            if (aerospace != null) response.put("hostedAerospace", aerospace);
            var air = supportManager.airInventory(getLocalPlayerNumber());
            if (air != null) {
                var targets = air.targets().stream().filter(visibleUnits::contains).toList();
                response.put("airStrike", new AirInventory(air.name(), air.available(), air.canDeclare(), targets, air.structures()));
            }
        }
        response.put("sitrep", tacticalMemory.snapshot());
        response.put("advancedAmmo", true);
        response.put("totalWarfare", totalWarfareRules());
        if (soloPrincess != null) {
            response.put("princess", soloPrincess.selector instanceof AdvancedSelector advanced
                  ? advanced.stats() : Map.of("status", "Standard Princess"));
        }
        response.put("bspLimit", soloBspLimit);
        response.put("asyncReports", asyncReports);
        if (asyncReports) response.put("reportHistory", List.copyOf(reportHistory));
        response.put("canSurrender", canSurrender());
        response.put("surrenderPending", surrenderPending);
        return new Reply(200, response);
    }

    private static boolean surrenderPhase(GamePhase phase) {
        return !phase.isUnknown() && !phase.isLounge() && !phase.isSelection() && !phase.isExchange() && !phase.isVictory();
    }

    private boolean canSurrender() {
        var player = getLocalPlayer();
        return remoteAddress == null && isConnected() && outcome == null && player != null && !player.isObserver()
              && getGame().getPlayersList().stream().filter(candidate -> !candidate.isObserver())
                    .map(Player::getTeam).distinct().count() == 2
              && surrenderPhase(getGame().getPhase());
    }

    private Reply surrender(Surrender order) {
        if (order == null || !gameId.equals(order.gameId()) || !canSurrender()) {
            return error(409, "Surrender is unavailable for this match.");
        }
        if (!surrenderPending) {
            sendChat("/" + FORFEIT_COMMAND);
            surrenderPending = true;
        }
        return new Reply(202, Map.of("accepted", true));
    }

    enum SupportStrikeKind { AIR_ATTACK, ARTILLERY, AIR_COVER, BLUFF, MINEFIELD }

    enum SupportStrikeCard {
        BLUFF("Bluff", SupportStrikeKind.BLUFF, 5),
        LIGHT_AIR_STRIKE("Light Air Strike", SupportStrikeKind.AIR_ATTACK, 10),
        LIGHT_BOMBING("Light Bombing", SupportStrikeKind.AIR_ATTACK, 13),
        HEAVY_AIR_STRIKE("Heavy Air Strike", SupportStrikeKind.AIR_ATTACK, 16),
        HEAVY_BOMBING("Heavy Bombing", SupportStrikeKind.AIR_ATTACK, 18),
        STRAFING("Strafing", SupportStrikeKind.AIR_ATTACK, 22),
        LIGHT_AIR_COVER("Light Air Cover", SupportStrikeKind.AIR_COVER, 5),
        HEAVY_AIR_COVER("Heavy Air Cover", SupportStrikeKind.AIR_COVER, 8),
        ARROW_IV("Arrow IV", SupportStrikeKind.ARTILLERY, 16),
        THUMPER("Thumper", SupportStrikeKind.ARTILLERY, 12),
        SNIPER("Sniper", SupportStrikeKind.ARTILLERY, 16),
        LONG_TOM("Long Tom", SupportStrikeKind.ARTILLERY, 24),
        SMOKE_ARROW_IV("Arrow IV Smoke", SupportStrikeKind.ARTILLERY, SupportSmokeType.ARROW_IV.bsp),
        SMOKE_THUMPER("Thumper Smoke", SupportStrikeKind.ARTILLERY, SupportSmokeType.THUMPER.bsp),
        SMOKE_SNIPER("Sniper Smoke", SupportStrikeKind.ARTILLERY, SupportSmokeType.SNIPER.bsp),
        SMOKE_LONG_TOM("Long Tom Smoke", SupportStrikeKind.ARTILLERY, SupportSmokeType.LONG_TOM.bsp),
        COPPERHEAD_THUMPER("Thumper Copperhead", SupportStrikeKind.ARTILLERY, THUMPER.bsp / 2),
        COPPERHEAD_SNIPER("Sniper Copperhead", SupportStrikeKind.ARTILLERY, SNIPER.bsp / 2),
        COPPERHEAD_LONG_TOM("Long Tom Copperhead", SupportStrikeKind.ARTILLERY, LONG_TOM.bsp / 2),
        LIGHT_MINEFIELD("Light Minefield", SupportStrikeKind.MINEFIELD, 3),
        MEDIUM_MINEFIELD("Medium Minefield", SupportStrikeKind.MINEFIELD, 5),
        HEAVY_MINEFIELD("Heavy Minefield", SupportStrikeKind.MINEFIELD, 8);

        final String title;
        final SupportStrikeKind kind;

        SupportSmokeType smokeType() {
            return switch (this) {
                case SMOKE_ARROW_IV -> SupportSmokeType.ARROW_IV;
                case SMOKE_THUMPER -> SupportSmokeType.THUMPER;
                case SMOKE_SNIPER -> SupportSmokeType.SNIPER;
                case SMOKE_LONG_TOM -> SupportSmokeType.LONG_TOM;
                default -> null;
            };
        }

        int copperheadGroups() {
            return switch (this) {
                case COPPERHEAD_THUMPER -> 1;
                case COPPERHEAD_SNIPER -> 2;
                case COPPERHEAD_LONG_TOM -> 3;
                default -> 0;
            };
        }

        boolean isHostedArtillery() {
            return this == ARROW_IV || this == THUMPER || this == SNIPER || this == LONG_TOM
                  || smokeType() != null || copperheadGroups() > 0;
        }

        boolean isBombing() {
            return this == LIGHT_BOMBING || this == HEAVY_BOMBING;
        }

        boolean isAirStrikeOrBombing() {
            return isBombing() || this == LIGHT_AIR_STRIKE || this == HEAVY_AIR_STRIKE;
        }

        int bombingTargetNumber() {
            return this == HEAVY_BOMBING ? 7 : 5;
        }
        final int bsp;

        SupportStrikeCard(String title, SupportStrikeKind kind, int bsp) {
            this.title = title;
            this.kind = kind;
            this.bsp = bsp;
        }

        StrikePrice price() {
            return new StrikePrice(name(), title, kind, bsp, bsp * 20);
        }
    }

    record StrikePrice(String id, String name, SupportStrikeKind kind, int bsp, int bv) {}

    static List<StrikePrice> priceStrikes(List<SupportStrikeCard> cards, boolean hiddenAerospace) {
        if (cards == null) return List.of();
        var prices = new ArrayList<StrikePrice>();
        boolean bluffPurchased = false;
        for (var card : cards) {
            if (card == null) throw new IllegalArgumentException("Choose a Strike card from the catalog.");
            if (card.kind == SupportStrikeKind.BLUFF) {
                if (!hiddenAerospace || bluffPurchased) {
                    throw new IllegalArgumentException("A side can purchase one Bluff when hidden aerospace is enabled.");
                }
                bluffPurchased = true;
            }
            prices.add(card.price());
        }
        return prices;
    }

    record SupportStrikePurchase(String id, int player, int side, SupportStrikeKind kind) {}
    record SupportStrikeDeclaration(String purchase, int round, String defendedPurchase) {}

    static final class SupportStrikeOrders {
        private final Map<String, SupportStrikePurchase> purchases = new LinkedHashMap<>();
        private final Map<String, SupportStrikeDeclaration> declared = new LinkedHashMap<>();

        SupportStrikeOrders(List<SupportStrikePurchase> inventory) {
            for (var purchase : inventory) {
                if (purchases.putIfAbsent(purchase.id(), purchase) != null) {
                    throw new IllegalArgumentException("Repeated Strike purchase ID.");
                }
            }
        }

        synchronized boolean declare(GamePhase phase, int round, int player, String id, String defended,
                                     boolean defenseOpen, boolean hiddenAir) {
            var purchase = purchases.get(id);
            if (purchase == null || purchase.player() != player || declared.containsKey(id)) return false;
            var kind = purchase.kind();
            if (kind == SupportStrikeKind.MINEFIELD) {
                if (!phase.isDeployMinefields() || defended != null) return false;
            } else {
                if (!phase.isFiring()) return false;
                if (kind == SupportStrikeKind.AIR_COVER) {
                    if (!defenseOpen || !mayDefend(purchase, round, defended)) return false;
                } else {
                    if (defended != null || defenseOpen || kind == SupportStrikeKind.BLUFF && !hiddenAir) return false;
                    if (countsTowardLimit(kind) && declared.values().stream()
                          .filter(order -> order.round() == round).map(order -> purchases.get(order.purchase()))
                          .filter(prior -> prior.player() == player && countsTowardLimit(prior.kind())).count() >= 3) {
                        return false;
                    }
                }
            }
            declared.put(id, new SupportStrikeDeclaration(id, round, defended));
            return true;
        }

        private boolean mayDefend(SupportStrikePurchase cover, int round, String defended) {
            var attack = purchases.get(defended);
            var order = declared.get(defended);
            return attack != null && attack.side() != cover.side() && order != null && order.round() == round
                  && (attack.kind() == SupportStrikeKind.AIR_ATTACK || attack.kind() == SupportStrikeKind.BLUFF);
        }

        private static boolean countsTowardLimit(SupportStrikeKind kind) {
            return kind == SupportStrikeKind.AIR_ATTACK || kind == SupportStrikeKind.ARTILLERY;
        }
    }

    enum SupportBuildingClass {
        CIVILIAN(0, 0, 0), LIGHT(8, 7, 1), MEDIUM(10, 9, 2), HEAVY(14, 10, 3),
        HARDENED(16, 11, 4), CASTLE_BRIAN(20, 13, 5);

        final int threshold;
        final int destroyTarget;
        final int interiorCheckBonus;

        SupportBuildingClass(int threshold, int destroyTarget, int interiorCheckBonus) {
            this.threshold = threshold;
            this.destroyTarget = destroyTarget;
            this.interiorCheckBonus = interiorCheckBonus;
        }
    }

    static int roofWeightExcess(SupportBuildingClass type, int mekWeightClass) {
        int safe = switch (type) {
            case CIVILIAN -> 0;
            case LIGHT -> 1;
            case MEDIUM -> 2;
            case HEAVY -> 3;
            case HARDENED -> 4;
            case CASTLE_BRIAN -> Integer.MAX_VALUE;
        };
        return Math.max(0, mekWeightClass - safe);
    }

    static boolean roofOverloaded(SupportBuildingClass type, int excessWeightClasses, int roll) {
        return type == SupportBuildingClass.CIVILIAN
              || excessWeightClasses > 0 && roll + 2 * excessWeightClasses >= type.destroyTarget;
    }

    record SupportBuildingLevels(int ground, int roof) {
        int height() { return roof - ground; }
    }

    static SupportBuildingLevels supportBuildingLevels(int ground, int buildingLevel, boolean absoluteRoof) {
        int roof = absoluteRoof ? buildingLevel : Math.addExact(ground, buildingLevel);
        if (roof < ground) throw new IllegalArgumentException("Building roof cannot be below ground.");
        return new SupportBuildingLevels(ground, roof);
    }

    static int inferredBuildingGround(Collection<Integer> neighboringLevels) {
        var counts = new TreeMap<Integer, Integer>();
        neighboringLevels.forEach(level -> counts.merge(level, 1, Integer::sum));
        int chosen = 0;
        int frequency = 0;
        for (var count : counts.entrySet()) {
            if (count.getValue() > frequency) {
                chosen = count.getKey();
                frequency = count.getValue();
            }
        }
        if (frequency == 0) throw new IllegalArgumentException("Building ground elevation is missing.");
        return chosen;
    }

    static boolean urbanMarker(Hex hex, String marker) {
        if (hex == null || hex.getTheme() == null) return false;
        return Arrays.stream(hex.getTheme().split("[ ,]+")).anyMatch(token -> token.equalsIgnoreCase("ttc-" + marker));
    }

    private static boolean assetInterior(BattlefieldSupportAsset asset) {
        if (asset.getPosition() == null || !asset.isInBuilding()) return false;
        var hex = asset.getGame().getHex(asset.getPosition(), asset.getBoardId());
        if (urbanMarker(hex, "garage")) return asset.getElevation() == 0 && !supportVtol(asset);
        return supportInfantry(asset) && asset.getMovementMode() != EntityMovementMode.INF_MOTORIZED;
    }

    static int supportInteriorEntryCost(SupportBuildingClass building, boolean garage, BFSAssetType type,
                                        boolean motorizedInfantry, boolean vtol, boolean castlePermission, int ordinaryCost) {
        boolean infantry = type == BFSAssetType.CONV_INFANTRY || type == BFSAssetType.BATTLE_ARMOR;
        if (vtol || building == SupportBuildingClass.CASTLE_BRIAN && !castlePermission) {
            throw new IllegalArgumentException("The Asset cannot enter this interior.");
        }
        if (garage && (infantry || type == BFSAssetType.VEHICLE)) return Math.addExact(ordinaryCost, 1);
        if (infantry && !motorizedInfantry) return 1;
        throw new IllegalArgumentException("The Asset cannot enter this interior.");
    }

    static boolean strikeWaterCover(Hex hex, Entity target) {
        return hex != null && hex.containsTerrain(Terrains.WATER)
              && target instanceof Mek && !target.isProne() && target.getElevation() == -1;
    }

    static boolean strikeWaterBlocks(Hex hex, Entity target, int location, int side) {
        return strikeWaterCover(hex, target) && target.removePartialCoverHits(location, LosEffects.COVER_HORIZONTAL, side);
    }

    static boolean validStrafingLine(List<Coords> line, Board board) {
        if (line.isEmpty() || line.size() > 5 || !line.stream().allMatch(board::contains)) return false;
        if (line.size() == 1) return true;
        var first = line.getFirst();
        var next = line.get(1);
        if (first.distance(next) != 1) return false;
        int direction = first.direction(next);
        return java.util.stream.IntStream.range(2, line.size())
              .allMatch(index -> first.translated(direction, index).equals(line.get(index)));
    }

    static boolean bombingDeckReaches(int deck, int elevation, int losLevel, boolean mek) {
        if (elevation >= deck) return elevation <= deck + 1;
        return losLevel == deck || !mek && losLevel == deck + 1;
    }

    static int artillerySpottingBonus(Coords target, List<?> launch, List<?> arrival) {
        for (var entry : List.of(launch, arrival)) {
            if (entry.size() != 3 || !Objects.equals(entry.get(0), target.getX())
                  || !Objects.equals(entry.get(1), target.getY())) return 0;
        }
        return Boolean.TRUE.equals(launch.get(2)) || Boolean.TRUE.equals(arrival.get(2)) ? 1 : 2;
    }

    static int supportBuildingCheckBonus(int damage) {
        return Math.max(0, (damage - 1) / 10 - 1);
    }

    static int supportProtectedCheck(int current, SupportBuildingClass building, boolean interiorInfantry,
                                     boolean sameBuildingInfantryHit) {
        if (!interiorInfantry || sameBuildingInfantryHit || building.interiorCheckBonus == 0) return current;
        return Math.max(current, Math.min(11, current + building.interiorCheckBonus));
    }

    static List<BoardLocation> supportTrailerFootprint(BoardLocation primary, int facing) {
        if (primary.isNoLocation() || facing < 0 || facing > 5) throw new IllegalArgumentException("Invalid Asset facing.");
        return List.of(primary, BoardLocation.of(primary.coords().translated((facing + 3) % 6), primary.boardId()));
    }

    static boolean supportFootprintFits(List<BoardLocation> footprint, java.util.function.Predicate<BoardLocation> playable,
          java.util.function.ToIntFunction<BoardLocation> terrainLevel, java.util.function.Predicate<BoardLocation> canOccupy) {
        if (footprint.isEmpty() || footprint.stream().anyMatch(hex -> !playable.test(hex) || !canOccupy.test(hex))) return false;
        int primaryLevel = terrainLevel.applyAsInt(footprint.getFirst());
        return footprint.stream().allMatch(hex -> terrainLevel.applyAsInt(hex) == primaryLevel);
    }

    static java.util.Optional<BoardLocation> supportScatter(BoardLocation intended, int directionRoll, int distance,
          java.util.function.Predicate<BoardLocation> remainsInArc, java.util.function.Predicate<BoardLocation> playable) {
        if (intended.isNoLocation() || directionRoll < 1 || directionRoll > 6 || distance < 0) {
            throw new IllegalArgumentException("Invalid scatter data.");
        }
        var impact = intended;
        for (int step = 1; step <= distance; step++) {
            var next = BoardLocation.of(intended.coords().translated(directionRoll - 1, step), intended.boardId());
            if (!remainsInArc.test(next)) break;
            impact = next;
        }
        return playable.test(impact) ? java.util.Optional.of(impact) : java.util.Optional.empty();
    }

    enum SupportSmokeType {
        THUMPER(6, 0), ARROW_IV(8, 1), SNIPER(8, 1), LONG_TOM(12, 2);

        final int bsp;
        final int radius;

        SupportSmokeType(int bsp, int radius) {
            this.bsp = bsp;
            this.radius = radius;
        }

        int bv() {
            return bsp * 20;
        }

        List<BoardLocation> footprint(BoardLocation impact, java.util.function.Predicate<BoardLocation> playable) {
            if (impact.isNoLocation() || !playable.test(impact)) return List.of();
            return impact.coords().allAtDistanceOrLess(radius).stream()
                  .map(coords -> BoardLocation.of(coords, impact.boardId())).filter(playable).toList();
        }
    }

    enum SmokeDensity { LIGHT, HEAVY }

    record SupportSmokeColumn(SmokeDensity density, int impactRound) {
        int height() { return 2; }
    }

    private record PendingSupportSmoke(long impactPhase, int impactRound, List<BoardLocation> footprint) {}

    static final class SupportSmoke {
        private final Set<String> impacts = new HashSet<>();
        private final Map<String, PendingSupportSmoke> pending = new LinkedHashMap<>();
        private final Map<BoardLocation, SupportSmokeColumn> artillery = new LinkedHashMap<>();

        boolean recordImpact(String strikeId, long phaseSequence, int round, SupportSmokeType type, BoardLocation impact,
                             java.util.function.Predicate<BoardLocation> playable) {
            if (!impacts.add(strikeId)) return false;
            pending.put(strikeId, new PendingSupportSmoke(phaseSequence, round, type.footprint(impact, playable)));
            return true;
        }

        boolean recordScatteredImpact(String strikeId, long phaseSequence, int round, SupportSmokeType type,
                                       BoardLocation intended, int directionRoll, int distance,
                                       java.util.function.Predicate<BoardLocation> remainsInArc,
                                       java.util.function.Predicate<BoardLocation> playable) {
            var impact = supportScatter(intended, directionRoll, distance, remainsInArc, playable);
            return impact.isPresent() ? recordImpact(strikeId, phaseSequence, round, type, impact.get(), playable)
                  : impacts.add(strikeId);
        }

        void onPhase(long phaseSequence, java.util.function.Predicate<BoardLocation> otherHeavy) {
            var iterator = pending.values().iterator();
            while (iterator.hasNext()) {
                var effect = iterator.next();
                if (effect.impactPhase() >= phaseSequence) continue;
                for (var hex : effect.footprint()) {
                    var column = artillery.get(hex);
                    if ((column == null || column.density() == SmokeDensity.LIGHT) && !otherHeavy.test(hex)) {
                        // A timed light column restarts its cycle. Fire smoke remains a separate source.
                        artillery.put(hex, new SupportSmokeColumn(SmokeDensity.HEAVY, effect.impactRound()));
                    }
                }
                iterator.remove();
            }
        }

        void onEnd(int round) {
            artillery.values().removeIf(column -> round >= column.impactRound() + 2);
            artillery.replaceAll((hex, column) -> column.density() == SmokeDensity.HEAVY
                  && round >= column.impactRound() + 1
                  ? new SupportSmokeColumn(SmokeDensity.LIGHT, column.impactRound()) : column);
        }

        Map<BoardLocation, SupportSmokeColumn> columns() {
            return Map.copyOf(artillery);
        }
    }

    static int supportObscuration(int underlying, int eligibleSmokeAndFog) {
        return Math.max(underlying, Math.min(2, underlying + eligibleSmokeAndFog));
    }

    record SupportTargetCover(int modifier, boolean fromTerrain) {}

    static SupportTargetCover supportTargetCover(int terrain, int tmm, boolean vtol) {
        return !vtol && terrain >= tmm ? new SupportTargetCover(terrain, true) : new SupportTargetCover(tmm, false);
    }

    enum SupportPlacement { ALLOWED, TOO_CLOSE, MISSING_OPPOSING_REFERENCE }

    static SupportPlacement emplacementDistance(BoardLocation candidate, Collection<BoardLocation> opposingZone,
                                                 Collection<BoardLocation> turnOneEntryEdge) {
        // A defined zone always takes precedence, including a zone assigned by a mission complication.
        var reference = opposingZone != null ? opposingZone : turnOneEntryEdge;
        if (reference == null || candidate.isNoLocation()) return SupportPlacement.MISSING_OPPOSING_REFERENCE;
        var distance = reference.stream().filter(hex -> !hex.isNoLocation() && hex.boardId() == candidate.boardId())
              .mapToInt(hex -> candidate.coords().distance(hex.coords())).min();
        if (distance.isEmpty()) return SupportPlacement.MISSING_OPPOSING_REFERENCE;
        return distance.getAsInt() >= 7 ? SupportPlacement.ALLOWED : SupportPlacement.TOO_CLOSE;
    }

    static List<BoardLocation> printedSouthEdge(Collection<BoardLocation> playable, int oddRow, int evenRow,
                                                java.util.function.Function<BoardLocation, Coords> printedCoords) {
        return playable.stream().filter(hex -> {
            var printed = printedCoords.apply(hex);
            return printed.getY() == ((printed.getX() & 1) == 1 ? oddRow : evenRow);
        }).toList();
    }

    record SupportCheck(int damage, int threshold, int target, Integer naturalRoll, int bonus,
                        boolean destroyed, int remainingCheck, int lastAttacker) {}

    static final class SupportDamage {
        private final boolean conventionalInfantry;
        private int turn = -1;
        private int damage;
        private int lastAttacker = Entity.NONE;
        private boolean antiInfantry;
        private boolean sameBuildingInfantryHit;
        private boolean resolved;

        SupportDamage(boolean conventionalInfantry) {
            this.conventionalInfantry = conventionalInfantry;
        }

        void apply(int round, int amount, int attacker, boolean antiInfantryDamage) {
            if (round < turn || amount <= 0) return;
            beginTurn(round);
            if (resolved) throw new IllegalStateException("The Battlefield Support check already ran this turn.");
            damage = Math.addExact(damage, amount);
            lastAttacker = attacker;
            antiInfantry |= antiInfantryDamage;
        }

        List<Object> checkpoint() {
            return new ArrayList<>(List.of(turn, damage, lastAttacker, antiInfantry, resolved, sameBuildingInfantryHit));
        }

        void restore(Object checkpoint) {
            if (checkpoint instanceof List<?> fields && fields.size() >= 5
                  && fields.get(0) instanceof Integer savedTurn && fields.get(1) instanceof Integer savedDamage
                  && fields.get(2) instanceof Integer savedAttacker && fields.get(3) instanceof Boolean savedAntiInfantry
                  && fields.get(4) instanceof Boolean savedResolved) {
                turn = savedTurn;
                damage = savedDamage;
                lastAttacker = savedAttacker;
                antiInfantry = savedAntiInfantry;
                resolved = savedResolved;
                sameBuildingInfantryHit = fields.size() > 5 && Boolean.TRUE.equals(fields.get(5));
            }
        }

        private void beginTurn(int round) {
            if (turn == round) return;
            turn = round;
            damage = 0;
            lastAttacker = Entity.NONE;
            antiInfantry = false;
            sameBuildingInfantryHit = false;
            resolved = false;
        }

        SupportCheck resolve(int round, int threshold, int currentCheck, int effectiveCheck,
                             int modifier, java.util.function.IntSupplier rollTwoDice) {
            if (round < turn) return null;
            beginTurn(round);
            if (resolved) return null;
            if (damage == 0 || damage < threshold) {
                resolved = true;
                return null;
            }
            int bonus = (damage - 1) / 10;
            Integer roll = currentCheck <= 2 ? null : rollTwoDice.getAsInt();
            if (roll != null && (roll < 2 || roll > 12)) throw new IllegalArgumentException("Expected a 2D6 roll.");
            boolean destroyed = roll == null || roll + bonus + modifier >= effectiveCheck;
            int remaining = destroyed ? 0 : currentCheck - (conventionalInfantry && antiInfantry ? 2 : 1);
            resolved = true;
            return new SupportCheck(damage, threshold, effectiveCheck, roll, bonus, destroyed, remaining, lastAttacker);
        }
    }

    static class ManagedGame extends TWGameManager {
        // Solo and hosted matches supply assembled boards and bypass the normal board builder.
        void initializeBoardElevators() {
            new megamek.server.IndustrialElevatorProcessor(this).initializeElevators();
        }

        @Override
        public void sendCurrentInfo(int connectionId) {
            super.sendCurrentInfo(connectionId);
            if (!getGame().getIndustrialElevators().isEmpty()) sendIndustrialElevatorUpdate();
        }

        private final Map<Integer, SupportDamage> supportDamage = new LinkedHashMap<>();
        private final Map<Integer, SupportFireOrder> supportFire = new LinkedHashMap<>();
        private final Map<Integer, SupportArrowOrder> supportArrows = new LinkedHashMap<>();
        private final Map<Integer, AssetArtilleryOrder> assetArtillery = new LinkedHashMap<>();
        private final Map<Integer, Integer> indirectSpots = new LinkedHashMap<>();
        private static final String ARTILLERY_TMM_PREFIX = "ttc.asset.artillery.tmm.";
        private SupportStrikeOrders artilleryOrders;
        private int artilleryOwner;
        private int artilleryBoard;
        private Set<BoardLocation> artilleryPredesignated = Set.of();
        private PendingArtillery pendingArtillery;
        private ArtilleryOrder artilleryReceipt;
        private int closedFiringRound = -1;

        private final Map<Integer, List<SupportStrikeCard>> boughtMines = new LinkedHashMap<>();
        private final Map<Integer, Coords> previousMinePositions = new HashMap<>();
        private final Map<Integer, MineRoute> mineRoutes = new HashMap<>();
        private final Map<Integer, MineInterruption> mineInterruptions = new HashMap<>();
        private final Map<Integer, MineClearShot> mineClearShots = new LinkedHashMap<>();
        private final Map<Integer, Coords> assetMovementOrigins = new HashMap<>();
        private final Set<Integer> fireTravelResolved = new HashSet<>();
        private final Map<Integer, AssetTransportOrder> assetTransportOrders = new LinkedHashMap<>();
        private final Map<Integer, UrbanMoveOrder> urbanMoveOrders = new HashMap<>();
        private static final String ASSET_CARRIED_PREFIX = "ttc.asset.transport.";
        private static final String POPUP_POSITION = "ttc.popup.position.";
        private static final String POPUP_ORDER = "ttc.popup.order.";
        private static final String POPUP_RELOCATION = "ttc.popup.relocation.";
        private final Map<Entity, List<WeaponMounted>> assetAmsCounters = new LinkedHashMap<>();
        private static final String URBAN_HEAT = "ttc.urban.heat";
        private static final String URBAN_BRIDGE_SPANS = "ttc.urban.bridge-spans";
        private static final String URBAN_COLLAPSE = "ttc.urban.collapse";
        private static final String URBAN_FIRE_SMOKE = "ttc.urban.fire-smoke.";
        private final ThreadLocal<Integer> criticalSeekerTarget = new ThreadLocal<>();

        private static MineCard mineCard(SupportStrikeCard card) {
            return switch (card) {
                case LIGHT_MINEFIELD -> new MineCard(2, 9);
                case MEDIUM_MINEFIELD -> new MineCard(4, 8);
                case HEAVY_MINEFIELD -> new MineCard(6, 7);
                default -> throw new IllegalArgumentException("Choose a minefield card.");
            };
        }

        private String mineKey(int owner, int slot, String field) {
            return "ttc.mine." + owner + "." + (slot == 0 ? "" : slot + ".") + field;
        }

        private synchronized List<MineInventory> mineInventories(int owner) {
            var cards = boughtMines.getOrDefault(owner, List.of());
            var saved = getGame().getVictoryContext();
            var result = new ArrayList<MineInventory>();
            for (int slot = 0; slot < cards.size(); slot++) {
                var card = cards.get(slot);
                var x = (Integer) saved.get(mineKey(owner, slot, "x"));
                var y = (Integer) saved.get(mineKey(owner, slot, "y"));
                var remaining = (Integer) saved.get(mineKey(owner, slot, "remaining"));
                result.add(new MineInventory(card.title, x == null && getGame().getPhase().isDeployment(),
                      x == null ? null : new PathHex(x, y), remaining == null ? mineCard(card).startGroups() : remaining, slot));
            }
            return result;
        }

        private synchronized MineInventory mineInventory(int owner) {
            var cards = mineInventories(owner);
            return cards.stream().filter(MineInventory::setupRequired).findFirst()
                  .orElse(cards.isEmpty() ? null : cards.getFirst());
        }

        private synchronized boolean mineSetupPending() {
            return getGame().getPhase().isDeployment() && boughtMines.keySet().stream()
                  .anyMatch(owner -> mineInventories(owner).stream().anyMatch(MineInventory::setupRequired));
        }

        private synchronized Reply placeMine(int owner, MineOrder order) {
            var cards = mineInventories(owner);
            int slot = order.slot() == null ? 0 : order.slot();
            if (slot < 0 || slot >= cards.size()) return error(409, "Minefield placement is closed.");
            var inventory = cards.get(slot);
            var coords = new PathHex(order.x(), order.y());
            if (coords.equals(inventory.knownHex())) return new Reply(200, mineInventory(owner));
            if (!inventory.setupRequired()) return error(409, "Minefield placement is closed.");
            var hex = getGame().getBoard(bombingBoard).getHex(order.x(), order.y());
            if (hex == null || hex.containsTerrain(Terrains.WATER)) return error(400, "Choose a playable land hex.");
            var purchases = boughtMines.get(owner);
            int already = cards.stream().filter(card -> coords.equals(card.knownHex()))
                  .mapToInt(card -> mineCard(purchases.get(card.slot())).startGroups()).sum();
            if (already + inventory.remaining() > 6) return error(400, "A force may place at most six initial mine groups in one hex.");
            var saved = getGame().getVictoryContext();
            saved.put(mineKey(owner, slot, "x"), order.x());
            saved.put(mineKey(owner, slot, "y"), order.y());
            saved.put(mineKey(owner, slot, "remaining"), inventory.remaining());
            return new Reply(202, mineInventory(owner));
        }

        private record GroundCollapse(int unit, BoardLocation cell, int elevation, SupportBuildingClass type, boolean bridge) {}
        private final ThreadLocal<GroundCollapse> groundCollapse = new ThreadLocal<>();
        private final ThreadLocal<Integer> jumpingMek = new ThreadLocal<>();

        boolean fortifiedDefense;

        boolean defenderMount(Board board, Entity unit, Coords coords) {
            return fortifiedDefense && unit.getOwner() != null && unit.getOwner().getTeam() == 2
                  && turretMount(board, unit, coords);
        }

        private boolean deployDefenderMount(int connectionId, Packet packet) throws InvalidPacketDataException {
            var game = getGame();
            if (!fortifiedDefense || !game.getPhase().isDeployment()) return false;
            var unit = game.getEntity(packet.getIntValue(0));
            if (unit == null || unit.getOwnerId() != connectionId || unit.isDeployed()) return false;
            var coords = packet.getCoords(1);
            int boardId = packet.getIntValue(2);
            if (boardId != unit.getBoardId() || coords == null) return false;
            var board = game.getBoard(boardId);
            if (!board.contains(coords) || !defenderMount(board, unit, coords)) return false;
            if (!allowedEmplacement(connectionId, boardId, coords)
                  || packet.getIntValue(4) != supportDeploymentElevation(board, unit, coords)) return true;
            // The native deployment processor checks the entity's zone a second time.
            int original = unit.getStartingPos(false);
            try {
                unit.setStartingPos(Board.START_ANY);
                super.handlePacket(connectionId, packet);
            } finally {
                unit.setStartingPos(original);
            }
            return true;
        }

        @Override
        public void handlePacket(int connectionId, Packet packet) {
            if (packet.command() == PacketCommand.ENTITY_DEPLOY) {
                try {
                    if (deployDefenderMount(connectionId, packet)) return;
                } catch (InvalidPacketDataException malformed) {
                    // Native deployment reports malformed packets.
                }
            }
            if (packet.command() != PacketCommand.ENTITY_MOVE) {
                super.handlePacket(connectionId, packet);
                return;
            }
            Integer jumper = null;
            var protectedLoads = new LinkedHashMap<Coords, IBuilding>();
            var originalFactors = new HashMap<Coords, Integer>();
            try {
                if (!boughtMines.isEmpty()) packet = prepareMineMovement(connectionId, packet);
                int id = packet.getIntValue(0);
                if (getGame().getEntity(id) instanceof Mek && packet.getObject(1) instanceof MovePath path
                      && path.isJumping()) jumper = id;
                else packet = prepareGroundLoad(connectionId, packet, protectedLoads);
            } catch (InvalidPacketDataException malformed) {
                // Preserve MegaMek's own malformed movement handling.
            }
            try {
                // The package-private ground handler would otherwise run a second, tonnage-based TW check.
                protectedLoads.forEach((coords, building) -> {
                    originalFactors.put(coords, building.getCurrentCF(coords));
                    building.setCurrentCF(10000, coords);
                });
                if (jumper != null) jumpingMek.set(jumper);
                super.handlePacket(connectionId, packet);
            } finally {
                jumpingMek.remove();
                groundCollapse.remove();
                originalFactors.forEach((coords, cf) -> {
                    var building = protectedLoads.get(coords);
                    if (building.hasCFIn(coords) && building.getCurrentCF(coords) == 10000) building.setCurrentCF(cf, coords);
                });
            }
        }

        @Override
        public boolean checkForCollapse(IBuilding building, Coords coords, boolean dueToDamage, Vector<Report> reports) {
            Integer jumper = jumpingMek.get();
            if (dueToDamage && jumper != null && building != null
                  && getGame().getEntity(jumper) instanceof Mek mek && mek.getBoardId() == building.getBoardId()
                  && coords.equals(mek.getPosition()) && getGame().getPhase().isMovement()
                  && OptionsConstants.RULES_CORE.equals(getGame().getOptions().stringOption(OptionsConstants.RULES_SYSTEM))) {
                var board = getGame().getBoard(building.getBoardId());
                var hex = board.getHex(coords);
                boolean bridge = hex.containsTerrain(Terrains.BRIDGE);
                int deck = hex.terrainLevel(bridge ? Terrains.BRIDGE_ELEV : Terrains.BLDG_ELEV);
                if (deck > 0 && mek.getElevation() == deck) {
                    jumpingMek.remove();
                    return checkRoofLoad(building, mek, coords, bridge);
                }
            }
            return super.checkForCollapse(building, coords, dueToDamage, reports);
        }

        private boolean checkRoofLoad(IBuilding building, Mek mek, Coords coords, boolean bridge) {
            var hex = getGame().getBoard(building.getBoardId()).getHex(coords);
            var type = supportBuildingClass(hex, building.getBuildingType().name());
            int excess = roofWeightExcess(type, mek.getWeightClass());
            int roll = excess == 0 || type == SupportBuildingClass.CIVILIAN ? 0 : Compute.d6(2);
            if (!roofOverloaded(type, excess, roll)) return false;
            var impact = BoardLocation.of(coords, building.getBoardId());
            addReport(supportReport(mek, mek.getShortName() + " overloads the structure at " + coords.getBoardNum() + "."));
            mek.setPosition(coords);
            collapseImmediately(impact, type, bridge);
            return true;
        }

        private Packet prepareGroundLoad(int connection, Packet packet, Map<Coords, IBuilding> protectedLoads)
              throws InvalidPacketDataException {
            var game = getGame();
            if (!game.getPhase().isMovement() || !OptionsConstants.RULES_CORE.equals(
                  game.getOptions().stringOption(OptionsConstants.RULES_SYSTEM))
                  || !(game.getEntity(packet.getIntValue(0)) instanceof Mek mek)) return packet;
            var turn = game.getPhase().isSimultaneous(game) ? game.getTurnForPlayer(connection) : game.getTurn();
            if (turn == null || !turn.isValid(connection, mek, game)) return packet;
            var path = packet.getMovePath(1);
            if (path == null || path.length() == 0 || path.isJumping()) return packet;
            path.setGame(game);
            path.setEntity(mek);
            path.compile(game, mek, false);
            if (!path.isMoveLegal()) return packet;
            var board = game.getBoard(mek.getBoardId());
            var previous = mek.getPosition();
            int index = 0;
            for (var step : path.getStepVector()) {
                index++;
                var coords = step.getPosition();
                if (Objects.equals(previous, coords)) continue;
                previous = coords;
                var building = board.getBuildingAt(coords);
                if (building == null) continue;
                var hex = board.getHex(coords);
                boolean bridge = hex.containsTerrain(Terrains.BRIDGE);
                int deck = hex.terrainLevel(bridge ? Terrains.BRIDGE_ELEV : Terrains.BLDG_ELEV);
                if (deck <= 0 || step.getElevation() != deck) continue;
                if (building.getCurrentCF(coords) > 0) protectedLoads.put(coords, building);
                var type = supportBuildingClass(hex, building.getBuildingType().name());
                int excess = roofWeightExcess(type, mek.getWeightClass());
                if (type != SupportBuildingClass.CIVILIAN && (excess == 0 || !roofOverloaded(type, excess, Compute.d6(2)))) continue;
                var prefix = path.clone();
                while (prefix.length() > index) prefix.removeLastStep();
                if (!prefix.isMoveLegal()) continue;
                groundCollapse.set(new GroundCollapse(mek.getId(), BoardLocation.of(coords, mek.getBoardId()), deck, type, bridge));
                return new Packet(PacketCommand.ENTITY_MOVE, mek.getId(), prefix);
            }
            return packet;
        }

        private void finishGroundLoad(int id) {
            var collapse = groundCollapse.get();
            if (collapse == null || collapse.unit() != id) return;
            var unit = getGame().getEntity(id);
            var cell = collapse.cell();
            if (unit == null || unit.getBoardId() != cell.boardId() || !cell.coords().equals(unit.getPosition())
                  || unit.getElevation() != collapse.elevation()) return;
            groundCollapse.remove();
            addReport(supportReport(unit, unit.getShortName() + " overloads the structure at " + cell.coords().getBoardNum() + "."));
            collapseImmediately(cell, collapse.type(), collapse.bridge());
        }

        private static final String FALL_CONFLICTS = "ttc.asset.fall-conflicts";
        private static final String WAITING_DISPLACEMENT = "ttc.asset.displacement";

        private void noteFallConflict(Mek mek) {
            var game = getGame();
            if (!game.getPhase().isMovement() || mek.getPosition() == null || game.getVictoryContext() == null) return;
            for (var unit : game.getEntitiesVector()) {
                if (!(unit instanceof BattlefieldSupportAsset asset) || asset.getAssetType() != BFSAssetType.VEHICLE
                      || supportVtol(asset) || unit.isDestroyed() || unit.getBoardId() != mek.getBoardId()
                      || unit.getElevation() != mek.getElevation() || !mek.getPosition().equals(unit.getPosition())) continue;
                var position = mek.getPosition();
                game.getVictoryContext().put(FALL_CONFLICTS + "." + unit.getId(), new ArrayList<>(List.of(
                      mek.getId(), position.getX(), position.getY(), mek.getBoardId(), game.getRoundCount())));
            }
        }

        private record DisplacementStep(Entity unit, Coords destination, int elevation, int drop) {}

        private List<DisplacementStep> displacementPlan(BattlefieldSupportAsset vehicle, Coords destination) {
            var game = getGame();
            var board = game.getBoard(vehicle.getBoardId());
            int direction = vehicle.getPosition().direction(destination);
            var steps = new ArrayList<DisplacementStep>();
            Entity mover = vehicle;
            while (board.contains(destination)) {
                var hex = board.getHex(destination);
                int previous = board.getHex(mover.getPosition()).getLevel() + mover.getElevation();
                int elevation = 0;
                if (hex.containsTerrain(Terrains.BRIDGE_ELEV)
                      && hex.getLevel() + hex.terrainLevel(Terrains.BRIDGE_ELEV) <= previous + 1) {
                    elevation = hex.terrainLevel(Terrains.BRIDGE_ELEV);
                }
                int rise = hex.getLevel() + elevation - previous;
                if (mover instanceof BattlefieldSupportAsset asset) {
                    boolean road = hex.containsAnyTerrainOf(Terrains.PAVEMENT, Terrains.ROAD);
                    if (asset.getAssetType() != BFSAssetType.VEHICLE || supportVtol(asset)
                          || hex.containsTerrain(Terrains.BUILDING) && !urbanMarker(hex, "garage")
                          || hex.containsTerrain(Terrains.FIRE) && !supportHas(asset, "FireResistant")
                          || rise > (road ? 2 : 1) || !supportGroundEntry(asset.getMovementMode(), hex, road,
                                supportHas(asset, "Snow"), elevation > 0)) return List.of();
                } else if (mover instanceof Mek mek) {
                    if (rise > mek.getMaxDisplacementElevationChange() || urbanMarker(hex, "castle-brian")
                          || mek.isLocationProhibited(destination, board.getBoardId(), elevation)) return List.of();
                } else if (!(mover instanceof Tank) || mover.isLocationProhibited(destination, board.getBoardId(), elevation)
                      || rise > mover.getMaxElevationChange()) return List.of();
                if (!footprintEndpoint(game, board, mover, destination, mover.getFacing(), elevation)) return List.of();
                steps.add(new DisplacementStep(mover, destination, elevation, rise < -1 ? -rise : 0));
                Entity blocker = null;
                for (var other : game.getEntitiesVector()) {
                    if (other == mover || other.isDestroyed() || other.getBoardId() != board.getBoardId()
                          || other.getElevation() != elevation || !destination.equals(other.getPosition())
                          || other instanceof Infantry || supportInfantryTarget(other)) continue;
                    if (blocker != null) return List.of();
                    blocker = other;
                }
                if (blocker == null) {
                    return Compute.stackingViolation(game, mover, elevation, destination, board.getBoardId(),
                          null, false, false) == null ? steps : List.of();
                }
                mover = blocker;
                destination = destination.translated(direction);
            }
            return List.of();
        }

        private List<PathHex> displacementSites(BattlefieldSupportAsset asset) {
            var open = new ArrayList<PathHex>();
            var occupied = new ArrayList<PathHex>();
            for (var next : asset.getPosition().allAdjacent()) {
                var plan = displacementPlan(asset, next);
                if (plan.isEmpty()) continue;
                var site = new PathHex(next.getX(), next.getY());
                if (plan.size() > 1) occupied.add(site);
                else open.add(site);
            }
            return open.isEmpty() ? occupied : open;
        }

        synchronized boolean awaitVehicleDisplacement() {
            var game = getGame();
            var saved = game.getVictoryContext();
            if (saved == null || !game.getPhase().isMovement()) return false;
            saved.remove(WAITING_DISPLACEMENT);
            for (var unit : game.getEntitiesVector()) {
                if (!(unit instanceof BattlefieldSupportAsset asset)) continue;
                String key = FALL_CONFLICTS + "." + unit.getId();
                if (!(saved.get(key) instanceof List<?> data) || data.size() != 5) continue;
                var mek = game.getEntity((Integer) data.get(0));
                var pos = new Coords((Integer) data.get(1), (Integer) data.get(2));
                if (unit.isDestroyed() || unit.isDoomed() || mek == null || mek.isDestroyed() || mek.isDoomed()
                      || !pos.equals(mek.getPosition()) || !pos.equals(unit.getPosition()) || mek.getElevation() != unit.getElevation()
                      || !data.get(3).equals(unit.getBoardId()) || mek.getBoardId() != unit.getBoardId()
                      || !data.get(4).equals(game.getRoundCount())) {
                    saved.remove(key);
                    continue;
                }
                if (displacementSites(asset).isEmpty()) {
                    saved.remove(key);
                    addReport(destroyEntity(asset, "no legal terrain for displacement"));
                    entityUpdate(asset.getId());
                    continue;
                }
                saved.put(WAITING_DISPLACEMENT, unit.getId());
                return true;
            }
            return false;
        }

        synchronized DisplacementChoice displacementChoice(int owner) {
            var game = getGame();
            var saved = game.getVictoryContext();
            if (!game.getPhase().isMovement() || saved == null || !(saved.get(WAITING_DISPLACEMENT) instanceof Integer id)
                  || !(game.getEntity(id) instanceof BattlefieldSupportAsset asset) || asset.getOwnerId() != owner
                  || asset.getPosition() == null) return null;
            var pos = asset.getPosition();
            return new DisplacementChoice(id, asset.getShortName(), new PathHex(pos.getX(), pos.getY()), displacementSites(asset));
        }

        synchronized Reply displaceVehicle(int owner, DisplacementOrder order) {
            var choice = displacementChoice(owner);
            var game = getGame();
            if (choice == null || order.round() != game.getRoundCount() || order.unit() != choice.unit()
                  || !choice.origin().equals(order.origin()) || order.destination() == null
                  || !choice.destinations().contains(order.destination())) return error(409, "Choose a current displacement hex.");
            var asset = (BattlefieldSupportAsset) game.getEntity(choice.unit());
            var to = new Coords(order.destination().x(), order.destination().y());
            var plan = displacementPlan(asset, to);
            if (plan.isEmpty()) return error(409, "That displacement path is no longer open.");
            game.getVictoryContext().remove(FALL_CONFLICTS + "." + choice.unit());
            game.getVictoryContext().remove(WAITING_DISPLACEMENT);
            for (var step : plan.reversed()) {
                var unit = step.unit();
                previousMinePositions.put(unit.getId(), unit.getPosition());
                unit.setPosition(step.destination());
                unit.setElevation(step.elevation());
                addReport(supportReport(unit, unit.getShortName() + " displaced to " + step.destination().getBoardNum() + "."));
                if (step.drop() > 0 && unit instanceof BattlefieldSupportAsset) {
                    var hit = new HitData(0);
                    hit.makeFallDamage(true);
                    hit.setGeneralDamageType(HitDamageType.DAMAGE_PHYSICAL_NONATTACK);
                    addReport(damageEntity(unit, hit, step.drop() * 10));
                }
                entityUpdate(unit.getId());
            }
            endCurrentPhase();
            return new Reply(202, order);
        }

        private record UrbanOrigin(BoardLocation cell, int altitude) {}
        private final Map<Integer, BoardLocation> blockedWallFalls = new HashMap<>();
        private final Map<Integer, UrbanOrigin> physicalOrigins = new HashMap<>();

        int displacementRoll() {
            return Compute.d6(2);
        }

        private void trackPhysicalDisplacement(int id) {
            var game = getGame();
            if (!game.getPhase().isPhysical() || !(game.getEntity(id) instanceof Mek mek)
                  || mek.getPosition() == null || mek.isDestroyed()
                  || !OptionsConstants.RULES_CORE.equals(game.getOptions().stringOption(OptionsConstants.RULES_SYSTEM))) return;
            var board = game.getBoard(mek.getBoardId());
            var coords = mek.getPosition();
            var hex = board.getHex(coords);
            if (hex == null) return;
            var cell = BoardLocation.of(coords, mek.getBoardId());
            var origin = physicalOrigins.put(id, new UrbanOrigin(cell, hex.getLevel() + mek.getElevation()));
            if (origin == null || origin.cell().equals(cell) || origin.cell().boardId() != cell.boardId()) return;
            var building = board.getBuildingAt(coords);
            if (building == null) return;
            var type = supportBuildingClass(hex, building.getBuildingType().name());
            boolean bridge = hex.containsTerrain(Terrains.BRIDGE);
            int deck = hex.terrainLevel(bridge ? Terrains.BRIDGE_ELEV : Terrains.BLDG_ELEV);
            if (deck <= 0) return;
            if (origin.altitude() >= hex.getLevel() + deck && mek.getElevation() == deck) {
                checkRoofLoad(building, mek, coords, bridge);
                return;
            }
            if (bridge) return;
            boolean castle = type == SupportBuildingClass.CASTLE_BRIAN;
            boolean wall = urbanMarker(hex, "wall") || urbanMarker(hex, "turret")
                  || building.getBuildingType().name().equals("WALL");
            boolean destroyed = !castle && (type == SupportBuildingClass.CIVILIAN || displacementRoll() >= type.destroyTarget);
            blockedWallFalls.remove(id);
            if (castle || wall && !destroyed) {
                var from = origin.cell().coords();
                mek.setPosition(from);
                mek.setElevation(origin.altitude() - board.getHex(from).getLevel());
                physicalOrigins.put(id, origin);
                if (!castle) blockedWallFalls.put(id, origin.cell());
                addReport(supportReport(mek, (castle ? "Castle Brian" : "Wall") + " blocks displacement at "
                      + coords.getBoardNum() + "."));
                return;
            }
            mek.setElevation(0);
            physicalOrigins.put(id, new UrbanOrigin(cell, hex.getLevel()));
            addReport(supportReport(mek, "Displacement into " + coords.getBoardNum()
                  + (destroyed ? " collapses the building." : " leaves the building standing.")));
            if (destroyed) collapseImmediately(cell, type, false);
        }

        @Override
        public Vector<Report> damageEntity(Entity target, HitData hit, int damage) {
            if (target instanceof Mek falling && hit != null && hit.isFallDamage()) noteFallConflict(falling);
            if (!(target instanceof Mek mek) || hit == null || !hit.isFallDamage()
                  || !blockedWallFalls.containsKey(target.getId())) return super.damageEntity(target, hit, damage);
            var blocked = blockedWallFalls.remove(target.getId());
            if (blocked.boardId() != mek.getBoardId() || !blocked.coords().equals(mek.getPosition())) {
                return super.damageEntity(mek, hit, damage);
            }
            var reports = super.damageEntity(mek, hit, damage);
            int extra = Math.round(Math.round(mek.getWeight() / 10.0) * getGame().getPlanetaryConditions().getGravity());
            mek.setLevelsFallen(mek.getLevelsFallen() + 1);
            reports.add(supportReport(mek, "Blocked wall displacement adds one level to the fall."));
            while (extra > 0 && !mek.isDestroyed()) {
                int group = Math.min(5, extra);
                var location = mek.rollHitLocation(ToHitData.HIT_NORMAL, hit.isRear() ? ToHitData.SIDE_REAR : ToHitData.SIDE_FRONT);
                location.makeFallDamage(true);
                reports.addAll(super.damageEntity(mek, location, group));
                extra -= group;
            }
            return reports;
        }

        private synchronized Packet prepareMineMovement(int connectionId, Packet packet) throws InvalidPacketDataException {
            var game = getGame();
            var entity = game.getEntity(packet.getIntValue(0));
            if (!game.getPhase().isMovement() || entity == null || entity.getPosition() == null
                  || entity.getBoardId() != bombingBoard || !mineEligible(entity)) return packet;
            var turn = game.getPhase().isSimultaneous(game) ? game.getTurnForPlayer(connectionId) : game.getTurn();
            if (turn == null || !turn.isValid(connectionId, entity, game)) return packet;
            mineInterruptions.remove(entity.getId());
            mineRoutes.remove(entity.getId());
            var path = packet.getMovePath(1);
            if (path == null || path.getStepVector().isEmpty()) return packet;
            path.setGame(game);
            path.setEntity(entity);
            path.compile(game, entity, false);
            if (!path.isMoveLegal()) return packet;

            var visits = new ArrayList<MineVisit>();
            boolean stopPending = false;
            var urban = urbanMoveOrders.get(entity.getId());
            boolean continuesIntoBuilding = urban != null && urban.entry() != null;
            var previous = entity.getPosition();
            var steps = path.getStepVector();
            for (int index = 0; index < steps.size(); index++) {
                var step = steps.get(index);
                var position = step.getPosition();
                if (path.isJumping() && index < steps.size() - 1) continue;
                if (Objects.equals(position, previous)) continue;
                previous = position;
                var rolls = step.getElevation() <= 0 ? rollMines(position) : List.<MineRoll>of();
                visits.add(new MineVisit(position, rolls));
                // Stacking can forbid a stop in the mined hex. Keep the hit at that
                // cell and interrupt at the first subsequent legal stopping point.
                stopPending |= !path.isJumping() && rolls.stream().anyMatch(MineRoll::hit);
                if (stopPending && (index < steps.size() - 1 || continuesIntoBuilding)) {
                    var prefix = path.clone();
                    while (prefix.length() > index + 1) prefix.removeLastStep();
                    if (prefix.isMoveLegal()) {
                        mineRoutes.put(entity.getId(), new MineRoute(List.copyOf(visits), position));
                        return new Packet(PacketCommand.ENTITY_MOVE, entity.getId(), prefix);
                    }
                }
            }
            if (!visits.isEmpty()) mineRoutes.put(entity.getId(), new MineRoute(List.copyOf(visits), null));
            return packet;
        }

        private synchronized boolean mineInterruptedAt(int unit, int x, int y) {
            return Objects.equals(mineInterruptions.get(unit), new MineInterruption(getGame().getRoundCount(), new Coords(x, y)));
        }

        private static boolean mineEligible(Entity unit) {
            var mode = unit.getMovementMode();
            return !(unit instanceof Infantry) && !(unit instanceof BattlefieldSupportAsset asset
                  && (asset.getAssetType() == BFSAssetType.CONV_INFANTRY || asset.getAssetType() == BFSAssetType.BATTLE_ARMOR))
                  && mode != EntityMovementMode.HOVER && mode != EntityMovementMode.VTOL && !unit.isAirborne();
        }

        @Override
        public void entityUpdate(int id, Vector<megamek.common.units.UnitLocation> path, boolean special,
              Map<megamek.common.units.UnitTargetPair, megamek.common.LosEffects> visibility) {
            concealDeployedPopup(id);
            finishGroundLoad(id);
            trackPhysicalDisplacement(id);
            triggerMineUpdates(id, path);
            finishUrbanMove(id);
            checkAssetFireTravel(id, path);
            if (getGame().getPhase().isMovement() && getGame().getEntity(id) != null
                  && getGame().getEntity(id).isDone()) detectPopups(getGame().getEntity(id));
            super.entityUpdate(id, path, special, visibility);
        }

        @Override
        public void assignAMS(Vector<AttackHandler> attacks, boolean handleArtillery) {
            var game = getGame();
            if (!supportDamage.isEmpty()) {
                for (var handler : attacks) {
                    if (!(handler instanceof WeaponHandler weapon) || weapon.toHit == null) continue;
                    var attack = weapon.getWeaponAttackAction();
                    if (attack.getTargetType() == Targetable.TYPE_ENTITY
                          && game.getEntity(attack.getTargetId()) instanceof BattlefieldSupportAsset defender) {
                        applyConventionalAssetTmm(game, defender, weapon.toHit);
                    }
                }
            }
            for (var handler : attacks) {
                var attack = handler.getWeaponAttackAction();
                if (attack != null) noteStructureAttack(attack);
            }
            super.assignAMS(attacks, handleArtillery);
            if (supportDamage.isEmpty() || !(EquipmentType.get("ISAntiMissileSystem") instanceof WeaponType ams)) return;
            for (var handler : attacks) {
                if (!(handler instanceof MissileWeaponHandler missile)) continue;
                var attack = missile.getWeaponAttackAction();
                if (attack.getTargetType() != Targetable.TYPE_ENTITY
                      || !(game.getEntity(attack.getTargetId()) instanceof BattlefieldSupportAsset asset)
                      || asset.isDestroyed() || asset.getPosition() == null || !supportHas(asset, "AMS")) continue;
                var firer = game.getEntity(attack.getEntityId());
                if (firer == null || !(firer.getEquipment(attack.getWeaponId()) instanceof WeaponMounted launcher)
                      || launcher.getType().hasFlag(WeaponType.F_ARROW_IV)
                      || launcher.getType().getAmmoType() == AmmoType.AmmoTypeEnum.NARC
                      || launcher.getType().getAmmoType() == AmmoType.AmmoTypeEnum.INARC) continue;
                // Counters are transient on native attacks. Give each missile salvo an independent counter
                // so an abstract Asset never needs an ammunition bin or a reload.
                var assigned = attack.getCounterEquipment();
                if (assigned != null && assigned.stream().anyMatch(counter ->
                      assetAmsCounters.getOrDefault(asset, List.of()).contains(counter))) continue;
                var counter = new WeaponMounted(asset, ams);
                counter.setLocation(Entity.LOC_NONE);
                asset.getEquipment().add(counter);
                assetAmsCounters.computeIfAbsent(asset, ignored -> new ArrayList<>()).add(counter);
                attack.addCounterEquipment(counter);
            }
        }

        private void clearAssetAmsCounters() {
            assetAmsCounters.forEach((asset, counters) -> asset.getEquipment().removeAll(counters));
            assetAmsCounters.clear();
        }

        private static boolean popup(Entity unit) {
            return unit instanceof BattlefieldSupportAsset asset && asset.getAssetType() == BFSAssetType.EMPLACEMENT
                  && supportHas(asset, "Popup");
        }

        private BoardLocation popupLocation(Entity unit) {
            var saved = getGame().getVictoryContext();
            if (saved == null || !(saved.get(POPUP_POSITION + unit.getId()) instanceof List<?> data)
                  || data.size() != 3) return null;
            return BoardLocation.of(new Coords((Integer) data.get(0), (Integer) data.get(1)), (Integer) data.get(2));
        }

        private synchronized void concealDeployedPopup(int unitId) {
            var game = getGame();
            var unit = game.getEntity(unitId);
            if (!game.getPhase().isDeployment() || !popup(unit) || !unit.isDeployed() || unit.getPosition() == null
                  || popupLocation(unit) != null) return;
            var position = unit.getPosition();
            game.getVictoryContext().put(POPUP_POSITION + unitId,
                  new ArrayList<>(List.of(position.getX(), position.getY(), unit.getBoardId())));
            if (unit.getBoardId() == bombingBoard) removeMinesAt(position);
            unit.setPosition(null);
        }

        private static int popupProbeRadius(Entity observer) {
            if (observer instanceof BattlefieldSupportAsset asset && supportHas(asset, "PRB")) return 4;
            return observer.hasBAP() ? observer.getBAPRange() : -1;
        }

        private boolean popupInProbeRange(Entity unit, BoardLocation location) {
            return getGame().getEntitiesVector().stream().anyMatch(observer -> !observer.isDestroyed()
                  && observer.getPosition() != null && observer.getBoardId() == location.boardId()
                  && observer.isEnemyOf(unit) && observer.getPosition().distance(location.coords()) <= popupProbeRadius(observer));
        }

        private static String popupContactKey(int team, int id) {
            return "ttc.popup.contact." + team + "." + id;
        }

        private synchronized void detectPopups(Entity observer) {
            if (observer.isDestroyed() || observer.getPosition() == null || observer.getOwner() == null) return;
            int range = popupProbeRadius(observer);
            if (range < 0) return;
            var game = getGame();
            for (var unit : game.getEntitiesVector()) {
                if (!popup(unit) || unit.isDestroyed() || unit.getPosition() != null || !observer.isEnemyOf(unit)) continue;
                var location = popupLocation(unit);
                if (location != null && location.boardId() == observer.getBoardId()
                      && observer.getPosition().distance(location.coords()) <= range) {
                    game.getVictoryContext().put(popupContactKey(observer.getOwner().getTeam(), unit.getId()), true);
                    if (popupRevealLegal(unit, location) && popupRetainsSite(unit, location)) revealPopup(unit, location);
                }
            }
        }

        synchronized List<PathHex> popupContacts(int owner) {
            var game = getGame();
            var player = game.getPlayer(owner);
            if (player == null || game.getVictoryContext() == null) return List.of();
            return game.getEntitiesVector().stream().filter(unit -> popup(unit) && unit.getPosition() == null && !unit.isDestroyed()
                  && unit.getOwner() != null && player.isEnemyOf(unit.getOwner())
                  && Boolean.TRUE.equals(game.getVictoryContext().get(popupContactKey(player.getTeam(), unit.getId()))))
                  .map(this::popupLocation).filter(Objects::nonNull)
                  .map(location -> new PathHex(location.coords().getX(), location.coords().getY())).distinct().toList();
        }

        private boolean popupRevealLegal(Entity unit, BoardLocation location) {
            var game = getGame();
            var board = game.getBoard(location.boardId());
            boolean blocked = game.getEntitiesVector().stream().anyMatch(other -> other.getId() != unit.getId()
                  && other.getBoardId() == location.boardId() && location.coords().equals(other.getPosition())
                  && other.getElevation() == unit.getElevation() && !other.isDestroyed()
                  && !(other instanceof Infantry) && !supportInfantryTarget(other));
            return !blocked && board.contains(location.coords())
                  && (defenderMount(board, unit, location.coords()) || !unit.isLocationProhibited(location.coords(), location.boardId(), unit.getElevation()))
                  && footprintEndpoint(game, board, unit, location.coords(), unit.getFacing(), unit.getElevation())
                  && Compute.stackingViolation(game, unit, unit.getElevation(), location.coords(), location.boardId(),
                        null, unit.climbMode(), false) == null;
        }

        private void forgetPopupContacts(int unit) {
            getGame().getVictoryContext().keySet().removeIf(key -> key.startsWith("ttc.popup.contact.")
                  && key.endsWith("." + unit));
        }

        private boolean popupRetainsSite(Entity unit, BoardLocation location) {
            var game = getGame();
            var contestants = game.getEntitiesVector().stream().filter(other -> popup(other) && !other.isDestroyed()
                  && Objects.equals(location, popupLocation(other))).toList();
            if (contestants.stream().noneMatch(unit::isEnemyOf)) return true;
            var tied = new ArrayList<>(contestants);
            while (tied.size() > 1) {
                var rolls = tied.stream().collect(java.util.stream.Collectors.toMap(Entity::getId, ignored -> Compute.d6()));
                int best = rolls.values().stream().mapToInt(Integer::intValue).max().orElseThrow();
                tied.removeIf(candidate -> rolls.get(candidate.getId()) < best);
            }
            var winner = tied.getFirst();
            for (var displaced : contestants) {
                if (displaced == winner) continue;
                game.getVictoryContext().remove(POPUP_POSITION + displaced.getId());
                game.getVictoryContext().remove(POPUP_ORDER + displaced.getId());
                game.getVictoryContext().put(POPUP_RELOCATION + displaced.getId(), true);
                forgetPopupContacts(displaced.getId());
                displaced.setPosition(null);
                entityUpdate(displaced.getId());
                addReport(supportReport(displaced, displaced.getShortName() + " lost the shared Popup site and must redeploy."));
            }
            return winner == unit;
        }

        private List<PathHex> popupRelocationHexes(Entity unit) {
            var board = getGame().getBoard(unit.getBoardId());
            var choices = new ArrayList<PathHex>();
            for (int x = 0; x < board.getWidth(); x++) {
                for (int y = 0; y < board.getHeight(); y++) {
                    var candidate = new Coords(x, y);
                    boolean mount = defenderMount(board, unit, candidate);
                    if ((mount || board.isLegalDeployment(candidate, unit))
                          && allowedEmplacement(unit.getOwnerId(), board.getBoardId(), candidate)
                          && (mount || !unit.isLocationProhibited(candidate, board.getBoardId(), 0))) choices.add(new PathHex(x, y));
                }
            }
            return choices;
        }

        private synchronized List<PopupView> popupViews(int owner) {
            var game = getGame();
            if (game.getVictoryContext() == null) return List.of();
            return game.getEntitiesVector().stream().filter(unit -> popup(unit) && unit.getOwnerId() == owner && !unit.isDestroyed())
                  .map(unit -> {
                      var location = popupLocation(unit);
                      if (location == null) {
                          return Boolean.TRUE.equals(game.getVictoryContext().get(POPUP_RELOCATION + unit.getId()))
                                ? new PopupView(unit.getId(), unit.getShortName(), null, true, false, false, null, popupRelocationHexes(unit))
                                : null;
                      }
                      boolean underground = unit.getPosition() == null;
                      var p = location.coords();
                      boolean open = !game.getPhase().isDeployment() && !game.getPhase().isLounge() && !game.getPhase().isVictory();
                      return new PopupView(unit.getId(), unit.getShortName(), new PathHex(p.getX(), p.getY()), underground,
                            open && underground,
                            open && !underground && !popupInProbeRange(unit, location),
                            (Boolean) game.getVictoryContext().get(POPUP_ORDER + unit.getId()), List.of());
                  }).filter(Objects::nonNull).toList();
        }

        private synchronized Reply queuePopup(int owner, PopupOrder order) {
            if (order.round() != getGame().getRoundCount()) return error(409, "The round has changed.");
            var view = popupViews(owner).stream().filter(popup -> popup.unit() == order.unit()).findFirst().orElse(null);
            if (order.relocation() != null) {
                if (view == null || !view.relocation().contains(order.relocation())) {
                    return error(400, "Choose a legal replacement emplacement hex.");
                }
                var unit = getGame().getEntity(order.unit());
                var position = new Coords(order.relocation().x(), order.relocation().y());
                getGame().getVictoryContext().put(POPUP_POSITION + unit.getId(),
                      new ArrayList<>(List.of(position.getX(), position.getY(), unit.getBoardId())));
                unit.setElevation(supportDeploymentElevation(getGame().getBoard(unit.getBoardId()), unit, position));
                getGame().getVictoryContext().remove(POPUP_RELOCATION + unit.getId());
                if (unit.getBoardId() == bombingBoard) removeMinesAt(position);
                return new Reply(202, order);
            }
            if (view == null || (order.reveal() ? !view.canReveal() : !view.canHide())) {
                return error(409, "This emplacement cannot change its position at the End Phase.");
            }
            var unit = getGame().getEntity(order.unit());
            if (order.reveal() && !popupRevealLegal(unit, popupLocation(unit))) {
                return error(409, "The emplacement cannot emerge while its hex is occupied.");
            }
            getGame().getVictoryContext().put(POPUP_ORDER + order.unit(), order.reveal());
            return new Reply(202, order);
        }

        private void revealPopup(Entity unit, BoardLocation location) {
            unit.setPosition(location.coords());
            unit.setBoardId(location.boardId());
            addReport(supportReport(unit, unit.getShortName() + " emerges at " + location.coords().getBoardNum() + "."));
            entityUpdate(unit.getId());
        }

        private synchronized void resolvePopups() {
            var game = getGame();
            for (var unit : game.getEntitiesVector()) {
                if (!popup(unit) || unit.isDestroyed()) continue;
                var choice = game.getVictoryContext().remove(POPUP_ORDER + unit.getId());
                var location = popupLocation(unit);
                if (location == null) continue;
                if (Boolean.TRUE.equals(choice) && unit.getPosition() == null && popupRevealLegal(unit, location)
                      && popupRetainsSite(unit, location)) {
                    revealPopup(unit, location);
                } else if (Boolean.FALSE.equals(choice) && unit.getPosition() != null && !popupInProbeRange(unit, location)) {
                    unit.setPosition(null);
                    forgetPopupContacts(unit.getId());
                    addReport(supportReport(unit, unit.getShortName() + " retracts underground."));
                    entityUpdate(unit.getId());
                }
            }
        }

        private static int assetCapacity(Entity carrier) {
            if (carrier instanceof BattlefieldSupportAsset asset) return supportSpecialValue(asset, "APC");
            return carrier instanceof Mek && carrier.isOmni() ? 2 : 0;
        }

        private static int assetPassengerSpace(Entity passenger) {
            if (!(passenger instanceof BattlefieldSupportAsset asset) || !supportInfantry(asset)) return 0;
            if (asset.getAssetType() == BFSAssetType.BATTLE_ARMOR) return 2;
            return asset.getMovementMode() == EntityMovementMode.INF_LEG
                  || asset.getMovementMode() == EntityMovementMode.INF_JUMP ? 1 : 0;
        }

        private static boolean canRideAssetCarrier(Entity carrier, Entity passenger) {
            if (assetPassengerSpace(passenger) == 0) return false;
            return !(carrier instanceof Mek) || passenger instanceof BattlefieldSupportAsset asset
                  && asset.getAssetType() == BFSAssetType.BATTLE_ARMOR && supportHas(asset, "Mechanized")
                  && carrier.getExternalUnits().isEmpty();
        }

        private synchronized List<EmbarkOption> embarkChoices(int unit) {
            var game = getGame();
            var carrier = game.getEntity(unit);
            if (carrier == null || carrier.isDeployed() || !game.getPhase().isDeployment()) return List.of();
            int capacity = assetCapacity(carrier);
            return game.getEntitiesVector().stream().filter(passenger -> passenger.getOwnerId() == carrier.getOwnerId()
                  && !passenger.isDestroyed() && !passenger.isDeployed() && passenger.getTransportId() == Entity.NONE
                  && passenger.shouldDeploy(game.getRoundCount()) && canRideAssetCarrier(carrier, passenger)
                  && assetPassengerSpace(passenger) <= capacity)
                  .map(passenger -> new EmbarkOption(passenger.getId(), passenger.getShortName(), assetPassengerSpace(passenger))).toList();
        }

        private synchronized boolean canStartEmbarked(int unit, List<Integer> passengers) {
            var carrier = getGame().getEntity(unit);
            if (carrier == null || new HashSet<>(passengers).size() != passengers.size()) return false;
            var options = embarkChoices(unit);
            int used = 0;
            for (int passenger : passengers) {
                var option = options.stream().filter(candidate -> candidate.unit() == passenger).findFirst().orElse(null);
                if (option == null) return false;
                used += option.capacity();
            }
            return used <= assetCapacity(carrier);
        }

        @Override
        public synchronized void loadUnit(Entity loader, Entity passenger, int bayNumber) {
            var game = getGame();
            if (!game.getPhase().isDeployment() || !supportInfantryTarget(passenger) || assetCapacity(loader) == 0) {
                super.loadUnit(loader, passenger, bayNumber);
                return;
            }
            if (!canStartEmbarked(loader.getId(), List.of(passenger.getId()))
                  || assetPassengers(loader).stream().mapToInt(ManagedGame::assetPassengerSpace).sum()
                        + assetPassengerSpace(passenger) > assetCapacity(loader)) return;
            game.removeTurnFor(passenger);
            send(getPacketHelper().createTurnListPacket());
            passenger.setDeployed(true);
            passenger.setDone(true);
            passenger.setTransportId(loader.getId());
            game.getVictoryContext().put(ASSET_CARRIED_PREFIX + passenger.getId(), loader.getId());
            entityUpdate(passenger.getId());
        }

        private List<BattlefieldSupportAsset> assetPassengers(Entity carrier) {
            return getGame().getEntitiesVector().stream().filter(BattlefieldSupportAsset.class::isInstance)
                  .map(BattlefieldSupportAsset.class::cast).filter(asset -> !asset.isDestroyed()
                        && asset.getTransportId() == carrier.getId()
                        && Objects.equals(getGame().getVictoryContext().get(ASSET_CARRIED_PREFIX + asset.getId()), carrier.getId()))
                  .toList();
        }

        private boolean assetCanBoard(Entity carrier, Entity passenger) {
            if (carrier.isDestroyed() || passenger.isDestroyed() || carrier.getPosition() == null
                  || !carrier.getPosition().equals(passenger.getPosition()) || carrier.getBoardId() != passenger.getBoardId()
                  || carrier.getElevation() != passenger.getElevation() || carrier.isAirborneVTOLorWIGE()
                  || carrier.isEnemyOf(passenger) || passenger.getTransportId() != Entity.NONE
                  || passenger.isUnloadedThisTurn() || assetPassengerSpace(passenger) == 0) return false;
            return canRideAssetCarrier(carrier, passenger);
        }

        private boolean assetCanDismount(Entity carrier, BattlefieldSupportAsset passenger) {
            if (carrier.getPosition() == null) return false;
            var game = getGame();
            var pos = carrier.getPosition();
            var hex = game.getHex(pos, carrier.getBoardId());
            int level = carrier.getElevation();
            if (AirborneDismountRules.isCarrierAirborne(carrier, hex, level)
                  && (carrier.getMovementMode() != EntityMovementMode.VTOL || level - hex.terrainLevel(Terrains.BLDG_ELEV) > 2
                        || !supportHas(passenger, "Zipline"))) return false;
            int landing = assetDismountElevation(carrier, hex);
            return !passenger.isLocationProhibited(pos, carrier.getBoardId(), landing)
                  && passenger.isElevationValid(landing, hex)
                  && Compute.stackingViolation(game, passenger, landing, pos, carrier.getBoardId(), null,
                        passenger.climbMode(), false) == null;
        }

        private static int assetDismountElevation(Entity carrier, Hex hex) {
            return AirborneDismountRules.isCarrierAirborne(carrier, hex, carrier.getElevation())
                  ? hex.terrainLevel(Terrains.BLDG_ELEV) : carrier.getElevation();
        }

        private synchronized AssetTransportStatus assetTransportStatus(int carrierId) {
            var game = getGame();
            var carrier = game.getEntity(carrierId);
            if (carrier == null || carrier.isDestroyed() || carrier.getPosition() == null) return null;
            int capacity = assetCapacity(carrier);
            if (capacity < 1) return null;
            var cargo = assetPassengers(carrier);
            int used = cargo.stream().mapToInt(ManagedGame::assetPassengerSpace).sum();
            boolean movement = game.getPhase().isMovement();
            var load = movement ? game.getEntitiesVector().stream().filter(passenger -> assetCanBoard(carrier, passenger)
                  && used + assetPassengerSpace(passenger) <= capacity)
                  .map(LiveGateway::passengerView).toList() : List.<Passenger>of();
            var unloading = movement ? cargo.stream().filter(passenger -> assetCanDismount(carrier, passenger))
                  .map(LiveGateway::passengerView).toList() : List.<Passenger>of();
            var pending = assetTransportOrders.values().stream().filter(order -> order.unit() == carrierId)
                  .map(AssetTransportOrder::passenger).toList();
            return new AssetTransportStatus(capacity, used, cargo.stream().map(LiveGateway::passengerView).toList(),
                  load, unloading, pending);
        }

        private synchronized Reply queueAssetTransport(int player, AssetTransportOrder order) {
            var game = getGame();
            var carrier = game.getEntity(order.unit());
            if (carrier == null || carrier.getOwnerId() != player || !game.getPhase().isMovement()
                  || order.round() != game.getRoundCount() || order.action() == null) return error(409, "Asset transport is unavailable.");
            var status = assetTransportStatus(order.unit());
            if (status == null) return error(409, "This unit cannot carry infantry Assets.");
            var options = order.action() == TransportAction.LOAD ? status.load() : status.unload();
            if (options.stream().noneMatch(passenger -> passenger.id() == order.passenger())) {
                return error(400, "The Asset is not in a legal position to board or dismount.");
            }
            var existing = assetTransportOrders.get(order.passenger());
            if (order.equals(existing)) return new Reply(200, order);
            if (existing != null) return error(409, "The passenger already has a transport order this round.");
            if (order.action() == TransportAction.LOAD) {
                int reserved = assetTransportOrders.values().stream()
                      .filter(queued -> queued.unit() == order.unit() && queued.action() == TransportAction.LOAD)
                      .mapToInt(queued -> assetPassengerSpace(game.getEntity(queued.passenger()))).sum();
                if (status.used() + reserved + assetPassengerSpace(game.getEntity(order.passenger())) > status.capacity()) {
                    return error(409, "This carrier's capacity is reserved.");
                }
            }
            assetTransportOrders.put(order.passenger(), order);
            return new Reply(202, order);
        }

        private synchronized void resolveAssetTransport() {
            var game = getGame();
            for (var order : assetTransportOrders.values()) {
                var carrier = game.getEntity(order.unit());
                if (carrier == null || carrier.isDestroyed() || !(game.getEntity(order.passenger()) instanceof BattlefieldSupportAsset passenger)
                      || passenger.isDestroyed() || order.round() != game.getRoundCount()) continue;
                if (order.action() == TransportAction.LOAD && assetCanBoard(carrier, passenger)
                      && assetPassengers(carrier).stream().mapToInt(ManagedGame::assetPassengerSpace).sum()
                            + assetPassengerSpace(passenger) <= assetCapacity(carrier)) {
                    passenger.setTransportId(carrier.getId());
                    passenger.setPosition(null);
                    passenger.setDone(true);
                    game.getVictoryContext().put(ASSET_CARRIED_PREFIX + passenger.getId(), carrier.getId());
                    addReport(supportReport(carrier, passenger.getShortName() + " boards " + carrier.getShortName() + "."));
                    entityUpdate(passenger.getId());
                } else if (order.action() == TransportAction.UNLOAD && assetPassengers(carrier).contains(passenger)
                      && assetCanDismount(carrier, passenger)) {
                    placeAssetPassenger(carrier, passenger);
                    addReport(supportReport(carrier, passenger.getShortName() + " dismounts from " + carrier.getShortName() + "."));
                    entityUpdate(passenger.getId());
                } else {
                    addReport(supportReport(carrier, passenger.getShortName() + " could not complete its transport order."));
                }
            }
            assetTransportOrders.clear();
        }

        private void placeAssetPassenger(Entity carrier, BattlefieldSupportAsset passenger) {
            var game = getGame();
            passenger.setTransportId(Entity.NONE);
            passenger.setPosition(carrier.getPosition());
            passenger.setBoardId(carrier.getBoardId());
            passenger.setElevation(assetDismountElevation(carrier, game.getHex(carrier.getPosition(), carrier.getBoardId())));
            passenger.setFacing(carrier.getFacing());
            passenger.setSecondaryFacing(carrier.getFacing());
            game.getVictoryContext().remove(ASSET_CARRIED_PREFIX + passenger.getId());
            game.getVictoryContext().put(ARTILLERY_TMM_PREFIX + passenger.getId(), game.getRoundCount());
        }

        private void releaseDestroyedAssetCarriers() {
            var game = getGame();
            if (game.getVictoryContext() == null) return;
            for (var unit : game.getEntitiesVector()) {
                if (!(unit instanceof BattlefieldSupportAsset asset) || asset.isDestroyed() || asset.getTransportId() == Entity.NONE
                      || !Objects.equals(game.getVictoryContext().get(ASSET_CARRIED_PREFIX + asset.getId()), asset.getTransportId())) continue;
                var carrier = game.getEntityFromAllSources(asset.getTransportId());
                if (carrier != null && !carrier.isDestroyed() && !carrier.isDoomed()) continue;
                game.getVictoryContext().remove(ASSET_CARRIED_PREFIX + asset.getId());
                if (carrier instanceof Mek && assetCanDismount(carrier, asset)) {
                    placeAssetPassenger(carrier, asset);
                    addReport(damageEntity(asset, new HitData(0), 35));
                } else {
                    asset.setTransportId(Entity.NONE);
                    addReport(destroyEntity(asset, "carrier destroyed"));
                }
                entityUpdate(asset.getId());
            }
        }

        synchronized boolean queueAssetRoof(int player, int unitId, int elevation) {
            var game = getGame();
            var unit = game.getEntity(unitId);
            var turn = game.getTurn();
            if (!game.getPhase().isMovement() || unit == null || unit.getOwnerId() != player || turn == null
                  || !turn.isValid(player, unit, game)) return false;
            var board = game.getBoard(unit.getBoardId());
            if (!Objects.equals(roofAccess(unit, board), elevation)
                  || Compute.stackingViolation(game, unit, elevation, unit.getPosition(), board.getBoardId(),
                        null, unit.climbMode(), false) != null) return false;
            urbanMoveOrders.put(unitId, new UrbanMoveOrder(unit.getPosition(), game.getRoundCount(), elevation, unit.getPosition()));
            return true;
        }

        synchronized boolean queueCarefulEntry(int player, int unitId, PathHex destination) {
            var game = getGame();
            var unit = game.getEntity(unitId);
            var turn = game.getTurn();
            var target = new Coords(destination.x(), destination.y());
            if (!game.getPhase().isMovement() || !(unit instanceof Mek mek) || unit.getOwnerId() != player || turn == null
                  || !turn.isValid(player, unit, game) || !carefulBuildingEntry(game, mek, target)) return false;
            urbanMoveOrders.put(unitId, new UrbanMoveOrder(unit.getPosition(), game.getRoundCount(), 0, target));
            return true;
        }

        synchronized boolean queueForcedEntry(int player, int id, ForcedEntry entry) {
            var game = getGame();
            var turn = game.getPhase().isSimultaneous(game) ? game.getTurnForPlayer(player) : game.getTurn();
            if (!game.getPhase().isMovement() || !(game.getEntity(id) instanceof Mek mek)
                  || mek.getOwnerId() != player || turn == null || !turn.isValid(player, mek, game)
                  || !canForceEntry(game, mek, entry.approach(), entry.destination()) || entry.cost() > mek.getRunMP()) return false;
            urbanMoveOrders.put(id, new UrbanMoveOrder(entry.approach(), game.getRoundCount(), 0, entry.destination(), entry));
            return true;
        }

        private void finishForcedEntry(Mek mek, ForcedEntry entry) {
            var game = getGame();
            var board = game.getBoard(mek.getBoardId());
            var dest = entry.destination();
            if (mek.getFacing() != entry.heading() || mek.getElevation() != 0 || mek.isProne()
                  || mineInterruptedAt(mek.getId(), entry.approach().getX(), entry.approach().getY())
                  || !canForceEntry(game, mek, entry.approach(), dest)) return;
            var rules = supportBuildingClass(board.getHex(dest), board.getBuildingAt(dest).getBuildingType().name());
            mek.setPosition(dest);
            mek.setFacing(entry.facing());
            mek.setSecondaryFacing(entry.facing());
            mek.delta_distance++;
            mek.mpUsed = entry.cost();
            mek.moved = entry.movement(mek);
            boolean collapse = rules == SupportBuildingClass.CIVILIAN;
            String result = "civilian structure destroyed";
            if (!collapse) {
                var psr = mek.getBasePilotingRoll(mek.moved);
                psr.addModifier(1, "Forced entry");
                int roll = entry.deliberate() ? 0 : mek.getCrew().rollPilotingSkill().getIntValue();
                result = entry.deliberate() ? "deliberate failure" : "piloting " + roll + " vs " + psr.getValue();
                if (entry.deliberate() || roll < psr.getValue()) {
                    int check = structureRoll();
                    collapse = check >= rules.destroyTarget;
                    result += ", building check " + check + " vs " + rules.destroyTarget;
                }
            }
            addReport(supportReport(mek, mek.getShortName() + " enters " + dest.getBoardNum() + " (" + result + ")."));
            triggerMineUpdates(mek.getId(), null);
            if (collapse) collapseImmediately(BoardLocation.of(dest, mek.getBoardId()), rules, false);
        }

        private synchronized void finishUrbanMove(int id) {
            var game = getGame();
            if (!game.getPhase().isMovement() || !urbanMoveOrders.containsKey(id)) return;
            var unit = game.getEntity(id);
            if (unit == null || !unit.isDone()) return;
            var order = urbanMoveOrders.remove(id);
            if (unit.isDestroyed() || !order.position().equals(unit.getPosition()) || order.round() != game.getRoundCount()) return;
            if (Compute.stackingViolation(game, unit, order.elevation(), order.destination(), unit.getBoardId(),
                  null, unit.climbMode(), false) != null) return;
            if (order.entry() != null) {
                finishForcedEntry((Mek) unit, order.entry());
                return;
            }
            unit.setElevation(order.elevation());
            if (!order.position().equals(order.destination())) {
                unit.setPosition(order.destination());
                triggerMineUpdates(id, null);
                unit.delta_distance = 1;
                unit.mpUsed = unit.getRunMP();
                unit.moved = EntityMovementType.MOVE_RUN;
                addReport(supportReport(unit, unit.getShortName() + " carefully enters the building at "
                      + order.destination().getBoardNum() + "."));
            } else {
                addReport(supportReport(unit, unit.getShortName() + (order.elevation() == 0 ? " descends from the roof." : " moves onto the roof.")));
            }
        }

        private void checkAssetFireTravel(int id, List<megamek.common.units.UnitLocation> path) {
            var game = getGame();
            if (!game.getPhase().isMovement() || !(game.getEntity(id) instanceof BattlefieldSupportAsset asset)
                  || asset.isDestroyed() || !asset.isDone() || asset.getPosition() == null
                  || supportHas(asset, "FireResistant") || !fireTravelResolved.add(id)) return;
            if (asset.getAssetType() == BFSAssetType.CONV_INFANTRY) return;
            var board = game.getBoard(asset.getBoardId());
            var previous = assetMovementOrigins.get(id);
            if (previous != null && board.getHex(previous).containsTerrain(Terrains.FIRE)) {
                addReport(damageEntity(asset, new HitData(0), 4));
            }
            if (path == null) return;
            for (var step : path) {
                if (step.boardId() != asset.getBoardId() || Objects.equals(previous, step.coords())) continue;
                previous = step.coords();
                var hex = board.getHex(previous);
                if (hex != null && hex.containsTerrain(Terrains.FIRE) && step.elevation() <= hex.terrainLevel(Terrains.BLDG_ELEV)) {
                    addReport(damageEntity(asset, new HitData(0), 4));
                }
            }
        }

        private void finishAssetMovementFire() {
            for (var unit : getGame().getEntitiesVector()) {
                if (!(unit instanceof BattlefieldSupportAsset asset) || asset.isDestroyed() || asset.getPosition() == null
                      || supportHas(asset, "FireResistant") || supportInfantry(asset) && asset.isInBuilding()) continue;
                checkAssetFireTravel(asset.getId(), null);
                var hex = getGame().getHex(asset.getPosition(), asset.getBoardId());
                if (hex.containsTerrain(Terrains.FIRE) && asset.getElevation() <= hex.terrainLevel(Terrains.BLDG_ELEV)) {
                    addReport(destroyEntity(asset, "ended movement in fire"));
                    entityUpdate(asset.getId());
                }
            }
        }

        private void applyAssetHeatAndInteriorFire() {
            for (var unit : getGame().getEntitiesVector()) {
                if (!(unit instanceof BattlefieldSupportAsset asset) || asset.isDestroyed() || asset.getPosition() == null) continue;
                boolean resistant = supportHas(asset, "FireResistant");
                int heat = resistant ? 0 : Math.max(0, asset.heatFromExternal);
                asset.heatFromExternal = 0;
                asset.heatBuildup = 0;
                asset.heat = 0;
                if (heat > 0) addReport(damageEntity(asset, new HitData(0), heat * 2));
                var hex = getGame().getHex(asset.getPosition(), asset.getBoardId());
                if (!resistant && supportInfantry(asset) && asset.isInBuilding() && hex.containsTerrain(Terrains.FIRE)) {
                    var type = asset.getAssetType() == BFSAssetType.CONV_INFANTRY ? DamageType.ANTI_INFANTRY : DamageType.NONE;
                    addReport(damageEntity(asset, new HitData(0), 10, false, type, false));
                }
            }
        }

        private String knownMineKey(int observer, int owner, int slot) {
            return "ttc.mine.detected." + observer + "." + owner + "." + slot;
        }

        private synchronized List<PathHex> detectedMinefields(int observer) {
            var result = new LinkedHashSet<PathHex>();
            var saved = getGame().getVictoryContext();
            for (int owner : boughtMines.keySet()) {
                if (!opponents(owner, observer)) continue;
                for (var mine : mineInventories(owner)) {
                    if (mine.knownHex() != null && mine.remaining() > 0
                          && Boolean.TRUE.equals(saved.get(knownMineKey(observer, owner, mine.slot())))) result.add(mine.knownHex());
                }
            }
            return List.copyOf(result);
        }

        private synchronized List<MineClearChoice> mineClearChoices(int player, Entity unit) {
            if (boughtMines.isEmpty() || unit == null || unit.getOwnerId() != player || unit.getBoardId() != bombingBoard
                  || !getGame().getPhase().isFiring() || mineClearShots.containsKey(unit.getId())) return List.of();
            var hexes = new LinkedHashSet<>(detectedMinefields(player));
            for (var mine : mineInventories(player)) {
                if (mine.knownHex() != null && mine.remaining() > 0) hexes.add(mine.knownHex());
            }
            var options = new ArrayList<MineClearChoice>();
            var board = getGame().getBoard(bombingBoard);
            for (var hex : hexes) {
                var target = new HexTarget(new Coords(hex.x(), hex.y()), board, Targetable.TYPE_HEX_CLEAR);
                for (var mount : unit.getWeaponList()) {
                    if (!mount.getType().hasFlag(WeaponType.F_MISSILE) || !mount.canFire() || mount.isUsedThisRound()) continue;
                    int weapon = unit.getEquipmentNum(mount);
                    for (var ammo : compatibleAmmo(unit, mount)) {
                        var type = ammo.getType();
                        if ((long) type.getRackSize() * type.getDamagePerShot() < 15
                              || !type.getMunitionType().contains(AmmoType.Munitions.M_STANDARD)) continue;
                        int bin = unit.getEquipmentNum(ammo);
                        var attack = new WeaponAttackAction(unit.getId(), target.getTargetType(), target.getId(), weapon);
                        attack.setAmmoId(bin);
                        attack.setAmmoMunitionType(type.getMunitionType());
                        var toHit = attack.toHit(getGame());
                        if (!toHit.cannotSucceed() && toHit.getValue() <= 12) {
                            options.add(new MineClearChoice(unit.getId(), unit.getShortName(), weapon, bin, mount.getName(),
                                  hex, Math.max(2, toHit.getValue())));
                            break;
                        }
                    }
                }
            }
            return options;
        }

        private synchronized boolean queueMineClear(int player, MineClearOrder order) {
            var game = getGame();
            var unit = game.getEntity(order.unit());
            var turn = game.getTurn();
            if (unit == null || turn == null || !turn.isValid(player, unit, game)
                  || game.getRoundCount() != order.round()) return false;
            var match = mineClearChoices(player, unit).stream()
                  .filter(choice -> choice.weapon() == order.weapon() && choice.ammo() == order.ammo()
                        && choice.hex().equals(order.hex())).findFirst();
            match.ifPresent(choice -> mineClearShots.put(unit.getId(), new MineClearShot(choice, order.round())));
            return match.isPresent();
        }

        private synchronized void resolveMineClearShots() {
            var game = getGame();
            for (var shot : mineClearShots.values()) {
                if (shot.round() != game.getRoundCount()) continue;
                var choice = shot.choice();
                var unit = game.getEntity(choice.unit());
                if (unit == null || !(unit.getEquipment(choice.weapon()) instanceof WeaponMounted weapon)
                      || !(unit.getEquipment(choice.ammo()) instanceof AmmoMounted ammo)
                      || !weapon.canFire() || ammo.getUsableShotsLeft() == 0) continue;
                ammo.setShotsLeft(ammo.getBaseShotsLeft() - 1);
                weapon.setUsedThisRound(true);
                unit.heatBuildup += weapon.getCurrentHeat();
                var position = new Coords(choice.hex().x(), choice.hex().y());
                int roll = Compute.d6(2);
                addReport(supportReport(unit, unit.getShortName() + " fires " + choice.name() + " to clear mines at "
                      + position.getBoardNum() + ". Rolled " + roll + " against " + choice.targetNumber() + "."));
                if (roll >= choice.targetNumber()) clearMinesAtImpact(position, "Missiles");
                entityUpdate(unit.getId());
            }
            mineClearShots.clear();
        }

        private void detectNearbyMines(Entity entity, Coords pos) {
            if (!getGame().getPhase().isMovement() || entity.isDestroyed() || !entity.isDeployed()
                  || entity.getBoardId() != bombingBoard || !(entity instanceof BattlefieldSupportAsset asset)
                  || asset.getSpecials().stream().noneMatch(special -> isSpecial(special.code(), "PRB"))) return;
            for (int owner : boughtMines.keySet()) {
                if (!opponents(owner, entity.getOwnerId())) continue;
                for (var mine : mineInventories(owner)) {
                    var hex = mine.knownHex();
                    if (hex != null && mine.remaining() > 0 && pos.distance(hex.x(), hex.y()) <= 4) {
                        getGame().getVictoryContext().put(knownMineKey(entity.getOwnerId(), owner, mine.slot()), true);
                    }
                }
            }
        }

        private synchronized void triggerMineUpdates(int id, List<megamek.common.units.UnitLocation> path) {
            if (boughtMines.isEmpty()) return;
            var entity = getGame().getEntity(id);
            if (entity == null || entity.getPosition() == null || entity.getBoardId() != bombingBoard) return;
            var pos = entity.getPosition();
            var previous = previousMinePositions.put(id, pos);
            if (getGame().getPhase().isDeployment()) {
                if (entity.isDeployed() && entity instanceof BattlefieldSupportAsset asset
                      && asset.getAssetType() == BFSAssetType.EMPLACEMENT) removeMinesAt(pos);
                return;
            }
            if (entity.isDone()) detectNearbyMines(entity, pos);
            if (!mineEligible(entity) || entity.isDestroyed()) return;
            var route = mineRoutes.get(id);
            if (route == null) {
                if (previous != null && !Objects.equals(previous, pos) && entity.getElevation() <= 0) {
                    triggerMines(entity, pos, rollMines(pos));
                }
                return;
            }
            // The engine can stop the unit before the plotted destination. Resolve only visited cells.
            var visited = path == null ? List.<Coords>of() : path.stream()
                  .filter(step -> step.boardId() == bombingBoard).map(megamek.common.units.UnitLocation::coords).toList();
            if (visited.isEmpty() && !entity.isDone()) return;
            mineRoutes.remove(id);
            boolean reachedEnd = pos.equals(route.visits().getLast().cell());
            int cursor = 0;
            for (var visit : route.visits()) {
                if (!visited.isEmpty()) {
                    while (cursor < visited.size() && !visit.cell().equals(visited.get(cursor))) cursor++;
                    if (cursor == visited.size()) break;
                    cursor++;
                } else if (!reachedEnd && !Objects.equals(visit.cell(), pos)) {
                    continue;
                }
                triggerMines(entity, visit.cell(), visit.rolls());
                if (Objects.equals(visit.cell(), route.interruption()) && Objects.equals(pos, route.interruption())) {
                    mineInterruptions.put(id, new MineInterruption(getGame().getRoundCount(), pos));
                }
            }
        }

        private List<MineRoll> rollMines(Coords cell) {
            var rolls = new ArrayList<MineRoll>();
            var coords = new PathHex(cell.getX(), cell.getY());
            for (var entry : boughtMines.entrySet()) {
                for (var inventory : mineInventories(entry.getKey())) {
                    if (inventory.remaining() > 0 && coords.equals(inventory.knownHex())) {
                        rolls.add(new MineRoll(entry.getKey(), inventory.slot(), Compute.d6(2),
                              mineCard(entry.getValue().get(inventory.slot())).targetNumber()));
                    }
                }
            }
            return rolls;
        }

        private void triggerMines(Entity unit, Coords cell, List<MineRoll> rolls) {
            for (var roll : rolls) {
                if (unit.isDestroyed()) return;
                var inventory = mineInventories(roll.owner()).get(roll.slot());
                if (inventory.remaining() == 0) continue;
                getGame().getVictoryContext().put(knownMineKey(unit.getOwnerId(), roll.owner(), roll.slot()), true);
                addReport(artilleryReport("Minefield triggered at " + cell.getBoardNum() + " by " + unit.getShortName()
                      + ". Rolled " + roll.roll() + " against " + roll.target() + "."));
                if (!roll.hit()) continue;
                getGame().getVictoryContext().put(mineKey(roll.owner(), roll.slot(), "remaining"), inventory.remaining() - 1);
                for (int group = 0; group < inventory.remaining(); group++) {
                    var hit = unit.rollHitLocation(unit instanceof Mek ? ToHitData.HIT_KICK : ToHitData.HIT_NORMAL, ToHitData.SIDE_FRONT);
                    addReport(damageEntity(unit, hit, 5, false, DamageType.NONE, false, true));
                }
            }
        }

        private void removeMinesAt(Coords impact) {
            var coords = new PathHex(impact.getX(), impact.getY());
            for (int owner : boughtMines.keySet()) {
                for (var mine : mineInventories(owner)) {
                    if (coords.equals(mine.knownHex())) getGame().getVictoryContext().put(mineKey(owner, mine.slot(), "remaining"), 0);
                }
            }
        }

        private final Map<Integer, Integer> hostedStrafing = new LinkedHashMap<>();
        private final Map<Integer, List<StrafeOrder>> strafeOrders = new LinkedHashMap<>();

        private String strafeSpentKey(int owner) {
            return "ttc.strafe.spent." + owner;
        }

        private int spentStrafing(int owner) {
            var spent = getGame().getVictoryContext().get(strafeSpentKey(owner));
            if (spent instanceof Number count) return count.intValue();
            return Boolean.TRUE.equals(spent) ? 1 : 0;
        }

        private synchronized StrikeAvailability strafeInventory(int owner) {
            var bought = hostedStrafing.get(owner);
            if (bought == null) return null;
            int queued = strafeOrders.getOrDefault(owner, List.of()).size();
            int remaining = Math.max(0, bought - spentStrafing(owner) - queued);
            int launchesLeft = strikeLaunchesLeft(owner);
            return new StrikeAvailability(remaining > 0, remaining > 0 && launchesLeft > 0
                  && getGame().getPhase().isFiring() && closedFiringRound != getGame().getRoundCount()
                  && !aerospaceLocked.contains(owner), remaining, launchesLeft);
        }

        private synchronized Reply declareStrafing(int owner, StrafeOrder order) {
            for (var prior : strafeOrders.getOrDefault(owner, List.of())) {
                if (prior.id().equals(order.id())) {
                    return prior.equals(order) ? new Reply(200, strafeInventory(owner))
                          : error(409, "This Strike ID is already in use.");
                }
            }
            if (aerospaceIdInUse(order.id())) return error(409, "This Strike ID is already in use.");
            var inventory = strafeInventory(owner);
            if (inventory == null || !inventory.canDeclare() || order.round() != getGame().getRoundCount()) {
                return error(409, "Declare an available Strafing Strike during Ranged Attack.");
            }
            var board = getGame().getBoard(bombingBoard);
            if (order.hexes() == null || order.hexes().stream().anyMatch(Objects::isNull)
                  || !validStrafingLine(order.hexes().stream().map(hex -> new Coords(hex.x(), hex.y())).toList(), board)) {
                return error(400, "Choose one to five consecutive hexes in a straight line.");
            }
            strafeOrders.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(order);
            return new Reply(202, strafeInventory(owner));
        }

        private synchronized void resolveStrafing() {
            var game = getGame();
            closedFiringRound = game.getRoundCount();
            var board = game.getBoard(bombingBoard);
            for (var entry : strafeOrders.entrySet()) {
                var orders = entry.getValue().stream().filter(strike -> strike.round() == closedFiringRound).toList();
                int owner = entry.getKey();
                game.getVictoryContext().put(strafeSpentKey(owner), spentStrafing(owner) + orders.size());
                for (var strike : orders) {
                    if (!intercepted(owner, strike.id(), SupportStrikeCard.STRAFING)) resolveStrafingOrder(strike, board);
                }
            }
            strafeOrders.clear();
        }

        private void resolveStrafingOrder(StrafeOrder strike, Board board) {
            var game = getGame();
            var line = strike.hexes().stream().map(hex -> new Coords(hex.x(), hex.y())).toList();
            addReport(artilleryReport("Strafing Strike over " + line.stream().map(Coords::getBoardNum)
                  .collect(java.util.stream.Collectors.joining(", ")) + "."));
            for (var unit : game.getEntitiesVector()) {
                var pos = unit.getPosition();
                if (unit.isDestroyed() || unit.getBoardId() != bombingBoard || !line.contains(pos)) continue;
                var hex = board.getHex(pos);
                if (hex.containsTerrain(Terrains.WATER) && unit.getElevation() + unit.getHeight() < 0) continue;
                int roll = Compute.d6(2);
                addReport(artilleryReport("Strafing against " + unit.getShortName() + " rolled " + roll + " against 7."));
                if (roll < 7) continue;
                int side = Compute.d6(2) == 12 ? ToHitData.SIDE_REAR : ToHitData.SIDE_FRONT;
                for (int group = 0; group < 3; group++) {
                    var hit = unit.rollHitLocation(ToHitData.HIT_NORMAL, side);
                    applyStrikeDamage(unit, hit, 5, side);
                }
            }
        }

        private final Map<Integer, List<SupportStrikeCard>> hostedAirCards = new LinkedHashMap<>();
        private final Map<Integer, List<AirOrder>> hostedAirOrders = new LinkedHashMap<>();
        private final Set<Integer> aerospaceLocked = new HashSet<>();
        private final Set<Integer> aerospaceDefenseDone = new HashSet<>();
        private final Map<String, AssignedCover> assignedCover = new LinkedHashMap<>();

        private boolean aerospaceBattle() {
            return !hostedAirCards.isEmpty();
        }

        private boolean openAerospacePhase() {
            return getGame().getPhase().isFiring() && closedFiringRound != getGame().getRoundCount();
        }

        private boolean activeAirPlayer(int owner) {
            var player = getGame().getPlayer(owner);
            return player != null && !player.isObserver() && getGame().getEntitiesVector().stream()
                  .anyMatch(unit -> unit.getOwnerId() == owner && unit.isDeployed() && !unit.isDestroyed());
        }

        private String aerospaceSpentKey(int owner, SupportStrikeCard card) {
            return "ttc.aerospace.spent." + owner + "." + card.name();
        }

        private int remainingAir(int owner, SupportStrikeCard card) {
            var spent = getGame().getVictoryContext().get(aerospaceSpentKey(owner, card));
            long used = spent instanceof Number count ? count.longValue() : 0;
            long queued = card.kind == SupportStrikeKind.AIR_COVER
                  ? assignedCover.values().stream().filter(order -> order.owner() == owner && order.card() == card).count()
                  : hostedAirOrders.getOrDefault(owner, List.of()).stream().filter(order -> order.card() == card).count();
            return (int) Math.max(0, hostedAirCards.getOrDefault(owner, List.of()).stream()
                  .filter(purchase -> purchase == card).count() - used - queued);
        }

        private void spendAir(int owner, SupportStrikeCard card) {
            var saved = getGame().getVictoryContext();
            var key = aerospaceSpentKey(owner, card);
            var prior = saved.get(key);
            saved.put(key, prior instanceof Number count ? count.intValue() + 1 : 1);
        }

        static int coverTargetNumber(SupportStrikeCard cover, SupportStrikeCard attack) {
            boolean light = attack == SupportStrikeCard.LIGHT_AIR_STRIKE || attack == SupportStrikeCard.LIGHT_BOMBING;
            boolean heavyAir = attack == SupportStrikeCard.HEAVY_AIR_STRIKE;
            return cover == SupportStrikeCard.LIGHT_AIR_COVER ? (light ? 4 : heavyAir ? 9 : 11)
                  : (light ? 9 : heavyAir ? 5 : 6);
        }

        private boolean hasCover(int owner) {
            return hostedAirCards.getOrDefault(owner, List.of()).stream()
                  .anyMatch(card -> card.kind == SupportStrikeKind.AIR_COVER && remainingAir(owner, card) > 0)
                  || assignedCover.values().stream().anyMatch(cover -> cover.owner() == owner);
        }

        private boolean opponents(int attacker, int defender) {
            var player = getGame().getPlayer(attacker);
            var opponent = getGame().getPlayer(defender);
            return player != null && opponent != null && player.isEnemyOf(opponent);
        }

        private boolean mustLockAerospace(int owner) {
            if (!activeAirPlayer(owner) || aerospaceLocked.contains(owner)) return false;
            boolean canAttack = hostedAirCards.getOrDefault(owner, List.of()).stream()
                  .anyMatch(card -> card.isAirStrikeOrBombing() && remainingAir(owner, card) > 0)
                  || !hostedAirOrders.getOrDefault(owner, List.of()).isEmpty();
            var strafe = strafeInventory(owner);
            canAttack |= (strafe != null && strafe.available()) || !strafeOrders.getOrDefault(owner, List.of()).isEmpty();
            return canAttack && hostedAirCards.keySet().stream().anyMatch(defender ->
                  activeAirPlayer(defender) && opponents(owner, defender) && hasCover(defender));
        }

        private List<HostedAttack> incomingAir(int owner) {
            var attacks = new ArrayList<HostedAttack>();
            hostedAirOrders.forEach((attacker, orders) -> {
                if (opponents(attacker, owner)) orders.forEach(order ->
                      attacks.add(new HostedAttack(attacker, order.id(), order.card())));
            });
            strafeOrders.forEach((attacker, orders) -> {
                if (opponents(attacker, owner)) orders.forEach(order ->
                      attacks.add(new HostedAttack(attacker, order.id(), SupportStrikeCard.STRAFING)));
            });
            return attacks;
        }

        private boolean attacksStillOpen() {
            return getGame().getPlayersList().stream().anyMatch(player -> mustLockAerospace(player.getId()));
        }

        private boolean needsAirDefense(int owner) {
            return activeAirPlayer(owner) && hasCover(owner) && !aerospaceDefenseDone.contains(owner)
                  && !incomingAir(owner).isEmpty();
        }

        private synchronized boolean hostedAirBlocksFire() {
            return aerospaceBattle() && openAerospacePhase()
                  && (attacksStillOpen() || hostedAirCards.keySet().stream().anyMatch(this::needsAirDefense));
        }

        private AirInventory hostedAirInventory(int owner, SupportStrikeCard card) {
            boolean available = remainingAir(owner, card) > 0;
            boolean canDeclare = openAerospacePhase() && available && strikeLaunchesLeft(owner) > 0 && !aerospaceLocked.contains(owner);
            var targets = canDeclare ? getGame().getEntitiesVector().stream().filter(unit -> validAirTarget(unit, owner))
                  .map(Entity::getId).toList() : List.<Integer>of();
            return new AirInventory(card.title, available, canDeclare, targets,
                  canDeclare && card.isBombing() ? bombingStructures() : List.of());
        }

        private synchronized HostedAerospace hostedAerospace(int owner, Set<Integer> visible) {
            if (!aerospaceBattle()) return null;
            var cards = hostedAirCards.getOrDefault(owner, List.of()).stream().distinct().toList();
            var offense = new ArrayList<HostedAirOption>();
            var cover = new ArrayList<HostedCoverOption>();
            for (var card : cards) {
                if (card.kind == SupportStrikeKind.AIR_COVER) {
                    cover.add(new HostedCoverOption(card, remainingAir(owner, card)));
                } else {
                    var inventory = hostedAirInventory(owner, card);
                    offense.add(new HostedAirOption(card, new AirInventory(inventory.name(), inventory.available(),
                          inventory.canDeclare(), inventory.targets().stream().filter(visible::contains).toList(),
                          inventory.structures()), remainingAir(owner, card)));
                }
            }
            boolean open = openAerospacePhase();
            boolean waiting = open && attacksStillOpen();
            boolean defend = open && !waiting && needsAirDefense(owner);
            var incoming = defend ? incomingAir(owner).stream().map(attack -> new IncomingAerospace(attack.id(),
                  attack.card().title, getGame().getPlayer(attack.owner()).getName(),
                  coverTargetNumber(SupportStrikeCard.LIGHT_AIR_COVER, attack.card()),
                  coverTargetNumber(SupportStrikeCard.HEAVY_AIR_COVER, attack.card()))).toList() : List.<IncomingAerospace>of();
            return new HostedAerospace(offense, cover, incoming, open && mustLockAerospace(owner), waiting,
                  defend, hostedAirBlocksFire());
        }

        private boolean aerospaceIdInUse(String id) {
            return hostedAirOrders.values().stream().flatMap(List::stream).anyMatch(order -> order.id().equals(id))
                  || strafeOrders.values().stream().flatMap(List::stream).anyMatch(order -> order.id().equals(id));
        }

        private synchronized Reply declareHostedAir(int owner, AirOrder order) {
            var card = order.card();
            if (card == null || !card.isAirStrikeOrBombing()) return error(400, "Choose an available air attack.");
            for (var prior : hostedAirOrders.getOrDefault(owner, List.of())) {
                if (prior.id().equals(order.id())) return prior.equals(order) ? new Reply(200, prior)
                      : error(409, "This Strike ID is already in use.");
            }
            if (aerospaceIdInUse(order.id())) return error(409, "This Strike ID is already in use.");
            var inventory = hostedAirInventory(owner, card);
            if (!inventory.canDeclare() || order.round() != getGame().getRoundCount()) {
                return error(409, "Declare an available air attack before locking declarations.");
            }
            boolean unit = order.target() != null && order.x() == null && order.y() == null
                  && inventory.targets().contains(order.target());
            boolean structure = card.isBombing() && order.target() == null && order.x() != null && order.y() != null
                  && bombingStructure(getGame().getBoard(bombingBoard).getHex(order.x(), order.y()));
            if (!unit && !structure) return error(400, "Choose an eligible target.");
            hostedAirOrders.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(order);
            return new Reply(202, order);
        }

        private synchronized Reply hostedAerospaceDecision(int owner, AerospaceDecision decision) {
            if (!aerospaceBattle() || !openAerospacePhase() || decision.round() != getGame().getRoundCount()) {
                return error(409, "The aerospace declaration window is closed.");
            }
            if (decision.lock() && decision.cover() == null && decision.attackId() == null) {
                if (!aerospaceLocked.contains(owner) && !mustLockAerospace(owner)) return error(409, "No declarations to lock.");
                aerospaceLocked.add(owner);
            } else if (!decision.lock() && decision.cover() == null && decision.attackId() == null) {
                if (!aerospaceDefenseDone.contains(owner) && (attacksStillOpen() || !needsAirDefense(owner))) {
                    return error(409, "The interception window is unavailable.");
                }
                aerospaceDefenseDone.add(owner);
            } else {
                var cover = decision.cover();
                if (decision.lock() || cover == null || cover.kind != SupportStrikeKind.AIR_COVER
                      || decision.id() == null || !decision.id().matches("[0-9a-f-]{36}")) return error(400, "Invalid interception assignment.");
                var assignment = new AssignedCover(owner, decision.attackId(), cover);
                var prior = assignedCover.get(decision.id());
                if (prior != null) return prior.equals(assignment) ? new Reply(200, Map.of("accepted", true))
                      : error(409, "This interception ID is already in use.");
                if (attacksStillOpen() || !needsAirDefense(owner) || remainingAir(owner, cover) == 0
                      || incomingAir(owner).stream().noneMatch(attack -> attack.id().equals(decision.attackId()))) {
                    return error(409, "This interception assignment is unavailable.");
                }
                assignedCover.put(decision.id(), assignment);
            }
            return new Reply(202, Map.of("accepted", true));
        }

        private final Set<String> canceledAirAttacks = new HashSet<>();

        private synchronized void resolveHostedAerospace() {
            closedFiringRound = getGame().getRoundCount();
            var defenses = new ArrayList<>(assignedCover.values());
            for (var defense : defenses) {
                var attack = incomingAir(defense.owner()).stream().filter(candidate ->
                      candidate.id().equals(defense.attackId())).findFirst().orElse(null);
                if (attack == null) continue;
                spendAir(defense.owner(), defense.card());
                int needed = coverTargetNumber(defense.card(), attack.card());
                int roll = Compute.d6(2);
                addReport(artilleryReport(defense.card().title + " against " + attack.card().title + " rolled "
                      + roll + " against " + needed + (roll >= needed ? " and intercepted." : " and missed.")));
                if (roll >= needed) canceledAirAttacks.add(attack.owner() + ":" + attack.id());
            }
            hostedAirOrders.forEach((owner, orders) -> {
                for (var order : orders) {
                    spendAir(owner, order.card());
                    if (intercepted(owner, order.id(), order.card())) continue;
                    if (order.target() == null) {
                        var aim = BoardLocation.of(new Coords(order.x(), order.y()), bombingBoard);
                        resolveBombing(order.card(), aim, null);
                    } else resolveAirAttack(order.card(), owner, order.target(), "");
                }
            });
            hostedAirOrders.clear();
            assignedCover.clear();
            aerospaceDefenseDone.clear();
            aerospaceLocked.clear();
        }

        private boolean intercepted(int owner, String id, SupportStrikeCard card) {
            if (!canceledAirAttacks.contains(owner + ":" + id)) return false;
            addReport(artilleryReport(card.title + " canceled by air cover."));
            return true;
        }

        private SupportStrikeCard airCard;
        private int airOwner;
        private AirOrder airOrder;
        private boolean airResolved;
        private SupportStrikeCard airCoverCard;
        private int airCoverOwner;
        private int raidOwner;
        private int raidRound;
        private int raidTarget;
        private Boolean interceptRaid;
        private boolean raidResolved;

        void configureAirCover(int owner, int opponent, SupportStrikeCard card) {
            airCoverCard = card;
            airCoverOwner = owner;
            raidOwner = opponent;
        }

        private synchronized void announcePracticeRaid() {
            if (airCoverCard == null || raidRound != 0 || !getGame().getPhase().isFiring()) return;
            getGame().getEntitiesVector().stream().filter(unit -> unit.getOwnerId() == airCoverOwner
                  && unit.isSelectableThisTurn() && validAirTarget(unit, raidOwner))
                  .min(Comparator.comparingInt(Entity::getId)).ifPresent(unit -> {
                      raidRound = getGame().getRoundCount();
                      raidTarget = unit.getId();
                  });
        }

        private synchronized AirCoverInventory airCoverInventory(int owner) {
            if (airCoverCard == null || airCoverOwner != owner) return null;
            var target = interceptRaid == null && !raidResolved && raidRound > 0
                  && raidRound == getGame().getRoundCount() && getGame().getPhase().isFiring()
                  ? getGame().getEntity(raidTarget) : null;
            return new AirCoverInventory(airCoverCard.title, !Boolean.TRUE.equals(interceptRaid),
                  target == null ? null : SupportStrikeCard.LIGHT_AIR_STRIKE.title,
                  target == null ? null : target.getShortName(),
                  target == null ? null : airCoverCard == SupportStrikeCard.LIGHT_AIR_COVER ? 4 : 9);
        }

        private synchronized boolean airCoverPending(int owner) {
            var inventory = airCoverInventory(owner);
            return inventory != null && inventory.incomingStrike() != null;
        }

        private synchronized Reply decideAirCover(int owner, AirCoverOrder order) {
            if (airCoverCard == null || owner != airCoverOwner || raidRound != order.round() || raidRound == 0) {
                return error(409, "This interception window is unavailable.");
            }
            if (interceptRaid != null) return interceptRaid == order.intercept()
                  ? new Reply(200, order) : error(409, "The air cover decision is already recorded.");
            if (!airCoverPending(owner)) return error(409, "This interception window is closed.");
            interceptRaid = order.intercept();
            return new Reply(202, order);
        }

        private synchronized void resolvePracticeRaid() {
            if (raidResolved || raidRound == 0 || raidRound != getGame().getRoundCount()) return;
            raidResolved = true;
            if (Boolean.TRUE.equals(interceptRaid)) {
                int required = airCoverCard == SupportStrikeCard.LIGHT_AIR_COVER ? 4 : 9;
                int roll = Compute.d6(2);
                addReport(artilleryReport(airCoverCard.title + " rolled " + roll + " against " + required
                      + (roll >= required ? " and intercepted the incoming Light Air Strike." : " and missed the interception.")));
                if (roll >= required) return;
            }
            resolveAirAttack(SupportStrikeCard.LIGHT_AIR_STRIKE, raidOwner, raidTarget, "Incoming ");
        }

        void configureAir(int owner, int boardId, SupportStrikeCard card) {
            bombingBoard = boardId;
            airOwner = owner;
            airCard = card;
        }

        private boolean validAirTarget(Entity target, int owner) {
            if (target == null || target.getOwner() == null || target.isDestroyed() || target.getPosition() == null
                  || !target.getOwner().isEnemyOf(getGame().getPlayer(owner))) return false;
            var board = getGame().getBoard(target.getBoardId());
            var hex = board == null ? null : board.getHex(target.getPosition());
            return hex != null && !hex.containsAnyTerrainOf(Terrains.BUILDING, Terrains.BRIDGE)
                  && (!hex.containsTerrain(Terrains.WATER) || target.getElevation() >= 0
                        || strikeWaterCover(hex, target));
        }

        private int bombingBoard;

        private static boolean bombingStructure(Hex hex) {
            return hex != null && hex.containsAnyTerrainOf(Terrains.BUILDING, Terrains.BRIDGE);
        }

        private List<PathHex> bombingStructures() {
            var board = getGame().getBoard(bombingBoard);
            var cells = new ArrayList<PathHex>();
            for (int x = 0; x < board.getWidth(); x++) {
                for (int y = 0; y < board.getHeight(); y++) {
                    if (bombingStructure(board.getHex(x, y))) cells.add(new PathHex(x, y));
                }
            }
            return cells;
        }

        private synchronized AirInventory airInventory(int owner) {
            if (airCard == null || airOwner != owner) return null;
            boolean available = airOrder == null;
            boolean canDeclare = available && openAerospacePhase() && strikeLaunchesLeft(owner) > 0;
            var targets = canDeclare ? getGame().getEntitiesVector().stream().filter(unit -> validAirTarget(unit, owner))
                  .map(Entity::getId).toList() : List.<Integer>of();
            return new AirInventory(airCard.title, available, canDeclare, targets,
                  canDeclare && airCard.isBombing() ? bombingStructures() : List.of());
        }

        private synchronized Reply declareAir(int owner, AirOrder order) {
            var inventory = airInventory(owner);
            if (inventory == null) return error(403, "No Air Strike available.");
            if (airOrder != null && airOrder.id().equals(order.id())) {
                return airOrder.equals(order) ? new Reply(200, airOrder)
                      : error(409, "This order ID already identifies another Strike.");
            }
            if (!inventory.canDeclare() || order.round() != getGame().getRoundCount()) {
                return error(409, "Declare an available Air Strike during Ranged Attack.");
            }
            boolean unit = order.target() != null && order.x() == null && order.y() == null
                  && inventory.targets().contains(order.target());
            boolean structure = airCard.isBombing() && order.target() == null && order.x() != null && order.y() != null
                  && bombingStructure(getGame().getBoard(bombingBoard).getHex(order.x(), order.y()));
            if (!unit && !structure) return error(400, "Choose an eligible target.");
            airOrder = order;
            return new Reply(202, order);
        }

        private synchronized void resolveAir() {
            var game = getGame();
            closedFiringRound = game.getRoundCount();
            if (airOrder == null || airResolved || airOrder.round() != closedFiringRound) return;
            airResolved = true;
            if (airOrder.target() == null) {
                var aim = BoardLocation.of(new Coords(airOrder.x(), airOrder.y()), bombingBoard);
                resolveBombing(airCard, aim, null);
            } else {
                resolveAirAttack(airCard, airOwner, airOrder.target(), "");
            }
        }

        private void resolveAirAttack(SupportStrikeCard card, int owner, int targetId, String prefix) {
            var target = getGame().getEntity(targetId);
            String name = prefix + card.title;
            if (!validAirTarget(target, owner)) {
                addReport(artilleryReport(name + " expended. Its target is no longer eligible."));
                return;
            }
            if (card.isBombing()) {
                resolveBombing(card, BoardLocation.of(target.getPosition(), target.getBoardId()), target);
                return;
            }
            boolean heavy = card == SupportStrikeCard.HEAVY_AIR_STRIKE;
            int required = heavy ? 6 : 5;
            int roll = Compute.d6(2);
            boolean hit = roll >= required;
            addReport(artilleryReport(name + " against " + target.getShortName() + " rolled " + roll
                  + " against " + required + (hit ? " and hit." : " and missed.")));
            if (!hit) return;
            int side = Compute.d6(2) == 12 ? ToHitData.SIDE_REAR : ToHitData.SIDE_FRONT;
            int groups = heavy ? 4 : 2;
            addReport(supportReport(target, name + " applies " + groups + " groups of 5."));
            for (int group = 0; group < groups; group++) {
                var location = target.rollHitLocation(ToHitData.HIT_NORMAL, side);
                applyStrikeDamage(target, location, 5, side);
            }
        }

        private void resolveBombing(SupportStrikeCard card, BoardLocation center, Entity target) {
            int required = card.bombingTargetNumber();
            int roll = Compute.d6(2);
            int groups = card == SupportStrikeCard.HEAVY_BOMBING ? 6 : 3;
            boolean direct = roll >= required;
            String aim = target == null ? center.coords().getBoardNum() : target.getShortName();
            addReport(artilleryReport(card.title + " against " + aim + " rolled " + roll
                  + " against " + required + (direct ? " and hit." : " and scattered.")));
            var board = getGame().getBoard(center.boardId());
            var impact = direct ? java.util.Optional.of(center) : supportScatter(center, Compute.d6(),
                  required - roll, cell -> true, cell -> board.getHex(cell.coords()) != null);
            if (impact.isEmpty()) {
                addReport(artilleryReport(card.title + " scattered off the board."));
                return;
            }
            var actual = impact.get();
            var hex = board.getHex(actual.coords());
            addReport(artilleryReport(card.title + " impacts " + actual.coords().getBoardNum() + "."));
            var occupants = getGame().getEntitiesVector().stream()
                  .filter(unit -> !unit.isDestroyed() && unit.getBoardId() == actual.boardId()
                        && actual.coords().equals(unit.getPosition()))
                  .filter(unit -> !direct || bombingStructure(hex) || unit == target)
                  .filter(unit -> bombingBlastReaches(hex, unit)).toList();
            checkBombingStructure(actual, hex, groups * 5);
            for (var unit : occupants) {
                int side = direct ? (Compute.d6(2) == 12 ? ToHitData.SIDE_REAR : ToHitData.SIDE_FRONT)
                      : unit.sideTable(center.coords());
                applyBombingGroups(card, unit, groups, side);
            }
        }

        private static boolean bombingBlastReaches(Hex hex, Entity unit) {
            int elevation = unit.getElevation();
            int losLevel = elevation + (unit instanceof Mek ? (unit.isProne() ? 1 : 2) : unit.getHeight());
            if (hex.containsTerrain(Terrains.WATER) && elevation + unit.getHeight() < 0) return false;
            if (hex.containsTerrain(Terrains.BRIDGE)) {
                return bombingDeckReaches(hex.terrainLevel(Terrains.BRIDGE_ELEV), elevation, losLevel, unit instanceof Mek);
            }
            if (hex.containsTerrain(Terrains.BUILDING)) return elevation < hex.terrainLevel(Terrains.BLDG_ELEV);
            return elevation <= 1 && losLevel >= 0;
        }

        private static SupportBuildingClass supportBuildingClass(Hex hex, String type) {
            if (urbanMarker(hex, "civilian")) return SupportBuildingClass.CIVILIAN;
            if (urbanMarker(hex, "castle-brian")) return SupportBuildingClass.CASTLE_BRIAN;
            return switch (type) {
                case "LIGHT" -> SupportBuildingClass.LIGHT;
                case "HEAVY" -> SupportBuildingClass.HEAVY;
                case "HARDENED", "WALL" -> SupportBuildingClass.HARDENED;
                default -> SupportBuildingClass.MEDIUM;
            };
        }

        private boolean sharesInteriorWithInfantry(Entity target, int attackerId) {
            var source = getGame().getEntity(attackerId);
            if (source == null || !source.isEnemyOf(target) || !(source instanceof Infantry || supportInfantryTarget(source))
                  || source.getBoardId() != target.getBoardId() || !target.isInBuilding()
                  || !(source instanceof BattlefieldSupportAsset asset ? assetInterior(asset) : source.isInBuilding())) return false;
            var board = getGame().getBoard(target.getBoardId());
            var building = board.getBuildingAt(target.getPosition());
            return building != null && building == board.getBuildingAt(source.getPosition());
        }

        static int structureIgnitionHeat(SupportBuildingClass type, int height) {
            return Math.max(0, height) * switch (type) {
                case CIVILIAN -> 0;
                case LIGHT -> 1;
                case MEDIUM -> 2;
                case HEAVY -> 3;
                case HARDENED -> 4;
                case CASTLE_BRIAN -> 5;
            };
        }

        @Override
        public Vector<Report> deliverInfernoMissiles(Entity attacker, Targetable target, int missiles, int called,
                                                      boolean areaEffect) {
            if (supportDamage.isEmpty() || target == null || target.getPosition() == null || missiles <= 0
                  || !(target.getTargetType() == Targetable.TYPE_BUILDING || target.getTargetType() == Targetable.TYPE_BLDG_IGNITE
                        || target.getTargetType() == Targetable.TYPE_HEX_IGNITE)) {
                return super.deliverInfernoMissiles(attacker, target, missiles, called, areaEffect);
            }
            var position = BoardLocation.of(target.getPosition(), target.getBoardId());
            var hex = getGame().getHex(position.coords(), position.boardId());
            if (hex == null || !hex.containsTerrain(Terrains.BUILDING)) {
                return super.deliverInfernoMissiles(attacker, target, missiles, called, areaEffect);
            }
            var building = getGame().getBoard(position.boardId()).getBuildingAt(position.coords());
            var type = supportBuildingClass(hex, building == null ? "UNKNOWN" : building.getBuildingType().name());
            if (type == SupportBuildingClass.CIVILIAN) {
                checkBombingStructure(position, hex, missiles * 2);
            } else {
                var saved = getGame().getVictoryContext();
                if (saved == null) {
                    saved = new HashMap<>();
                    getGame().setVictoryContext(saved);
                }
                var heat = pendingUrbanHeat();
                heat.merge(position, missiles * 2, Integer::sum);
                var rows = new ArrayList<ArrayList<Integer>>();
                heat.forEach((cell, total) -> rows.add(new ArrayList<>(List.of(cell.boardId(),
                      cell.coords().getX(), cell.coords().getY(), total))));
                saved.put(URBAN_HEAT, rows);
            }
            var report = artilleryReport("Inferno hits deliver " + (missiles * 2) + " heat to the structure at "
                  + position.coords().getBoardNum() + ".");
            return new Vector<>(List.of(report));
        }

        private static String urbanSmokeKey(BoardLocation position) {
            return URBAN_FIRE_SMOKE + position.boardId() + "." + position.coords().getX() + "." + position.coords().getY();
        }

        private Map<BoardLocation, Integer> pendingUrbanHeat() {
            var heat = new LinkedHashMap<BoardLocation, Integer>();
            var saved = getGame().getVictoryContext();
            if (saved == null || !(saved.get(URBAN_HEAT) instanceof List<?> rows)) return heat;
            for (var value : rows) {
                if (value instanceof List<?> row && row.size() == 4 && row.get(0) instanceof Integer board
                      && row.get(1) instanceof Integer x && row.get(2) instanceof Integer y && row.get(3) instanceof Integer total) {
                    heat.put(BoardLocation.of(new Coords(x, y), board), total);
                }
            }
            return heat;
        }

        void resolveUrbanIgnition() {
            var game = getGame();
            for (var entry : pendingUrbanHeat().entrySet()) {
                var position = entry.getKey();
                var board = game.getBoard(position.boardId());
                var hex = board.getHex(position.coords());
                var building = board.getBuildingAt(position.coords());
                if (building == null || hex.containsTerrain(Terrains.FIRE) || game.getPlanetaryConditions().getWeather().isAnyRain()
                      || game.getPlanetaryConditions().cannotStartFire() != null) continue;
                var type = supportBuildingClass(hex, building.getBuildingType().name());
                int threshold = structureIgnitionHeat(type, hex.terrainLevel(Terrains.BLDG_ELEV));
                if (threshold == 0 || entry.getValue() < threshold) continue;
                hex.addTerrain(new megamek.common.units.Terrain(Terrains.FIRE, Terrains.FIRE_LVL_NORMAL));
                addReport(artilleryReport("Building ignites at " + position.coords().getBoardNum() + "."));
                if (!hex.containsTerrain(Terrains.SMOKE)) {
                    hex.addTerrain(new megamek.common.units.Terrain(Terrains.SMOKE, 1));
                    game.getVictoryContext().put(urbanSmokeKey(position), true);
                }
                sendChangedHex(position.coords(), position.boardId());
            }
            if (game.getVictoryContext() != null) game.getVictoryContext().remove(URBAN_HEAT);
        }

        private Map<BoardLocation, SupportBuildingClass> pendingUrbanCollapses() {
            var pending = new LinkedHashMap<BoardLocation, SupportBuildingClass>();
            if (getGame().getVictoryContext() == null
                  || !(getGame().getVictoryContext().get(URBAN_COLLAPSE) instanceof List<?> entries)) return pending;
            for (var value : entries) {
                if (value instanceof List<?> row && row.size() == 4
                      && row.get(0) instanceof Integer board && row.get(1) instanceof Integer x
                      && row.get(2) instanceof Integer y && row.get(3) instanceof String kind) {
                    pending.put(BoardLocation.of(new Coords(x, y), board), SupportBuildingClass.valueOf(kind));
                }
            }
            return pending;
        }

        private void saveUrbanCollapses(Map<BoardLocation, SupportBuildingClass> pending) {
            var rows = new ArrayList<ArrayList<java.io.Serializable>>();
            pending.forEach((cell, kind) -> rows.add(new ArrayList<>(List.of(cell.boardId(),
                  cell.coords().getX(), cell.coords().getY(), kind.name()))));
            var game = getGame();
            if (game.getVictoryContext() == null) game.setVictoryContext(new HashMap<>());
            game.getVictoryContext().put(URBAN_COLLAPSE, rows);
        }

        private record StructureAttack(int attacker, BoardLocation cell) {}
        private record StructuralHit(BoardLocation cell, int damage, Report report) {}
        private final Set<StructureAttack> structureAttacks = new HashSet<>();
        private final List<StructuralHit> structuralHits = new ArrayList<>();

        void noteStructureAttack(megamek.common.actions.AttackAction attack) {
            var game = getGame();
            if (attack.getTargetType() != Targetable.TYPE_BUILDING
                  || !OptionsConstants.RULES_CORE.equals(game.getOptions().stringOption(OptionsConstants.RULES_SYSTEM))
                  || !(game.getPhase().isFiring() || game.getPhase().isPhysical())) return;
            var target = game.getTarget(attack.getTargetType(), attack.getTargetId());
            if (target == null || target.getPosition() == null) return;
            var cell = BoardLocation.of(target.getPosition(), target.getBoardId());
            structureAttacks.add(new StructureAttack(attack.getEntityId(), cell));
        }

        @Override
        public Vector<Report> damageBuilding(IBuilding building, int damage, Coords coords) {
            if (building == null || damage <= 0 || structureAttacks.isEmpty()) {
                return super.damageBuilding(building, damage, coords);
            }
            var cell = BoardLocation.of(coords, building.getBoardId());
            if (structureAttacks.stream().noneMatch(attack -> attack.cell().equals(cell))) {
                return super.damageBuilding(building, damage, coords);
            }
            // The native attack handler assigns the subject after this callback returns.
            var report = artilleryReport("Structural hit at " + coords.getBoardNum() + " for " + damage + ".");
            structuralHits.add(new StructuralHit(cell, damage, report));
            return new Vector<>(List.of(report));
        }

        void resolveStructuralHits() {
            var totals = new LinkedHashMap<StructureAttack, Integer>();
            for (var hit : structuralHits) {
                var attack = new StructureAttack(hit.report().subject, hit.cell());
                if (structureAttacks.contains(attack)) totals.merge(attack, hit.damage(), Integer::sum);
            }
            structuralHits.clear();
            structureAttacks.clear();
            totals.forEach((attack, damage) -> {
                var cell = attack.cell();
                var hex = getGame().getHex(cell.coords(), cell.boardId());
                if (hex != null) checkBombingStructure(cell, hex, damage);
            });
        }

        @Override
        public Vector<Report> resolveCrewConsciousness() {
            if (getGame().getPhase().isFiring() || getGame().getPhase().isPhysical()) {
                resolveStructuralHits();
                resolveBombingCollapses();
            }
            return super.resolveCrewConsciousness();
        }

        int structureRoll() {
            return Compute.d6(2);
        }

        void checkBombingStructure(BoardLocation impact, Hex hex, int damage) {
            var board = getGame().getBoard(impact.boardId());
            var structure = board.getBuildingAt(impact.coords());
            boolean bridge = hex.containsTerrain(Terrains.BRIDGE);
            if (bridge ? !hex.containsAnyTerrainOf(Terrains.ROAD, Terrains.PAVEMENT)
                  : !hex.containsTerrain(Terrains.BUILDING)) return;
            var bombingCollapses = pendingUrbanCollapses();
            if (bombingCollapses.containsKey(impact)) return;
            var type = structure == null ? "UNKNOWN" : structure.getBuildingType().name();
            var rules = supportBuildingClass(hex, type);
            if (rules == SupportBuildingClass.CIVILIAN) {
                if (damage <= 0) return;
                addReport(artilleryReport((bridge ? "Civilian bridge segment" : "Civilian building")
                      + " destroyed at " + impact.coords().getBoardNum() + "."));
            } else {
                if (damage < rules.threshold) return;
                int total = structureRoll() + supportBuildingCheckBonus(damage);
                addReport(artilleryReport((bridge ? "Bridge segment " : "Building hex ") + impact.coords().getBoardNum()
                      + " takes " + damage + " structural damage and rolls " + total + " against " + rules.destroyTarget
                      + (total >= rules.destroyTarget ? "; destroyed." : "; holds.")));
                if (total < rules.destroyTarget) return;
            }
            appendUrbanCollapse(bombingCollapses, impact, rules, bridge);
            saveUrbanCollapses(bombingCollapses);
        }

        private void appendUrbanCollapse(Map<BoardLocation, SupportBuildingClass> collapses, BoardLocation impact,
              SupportBuildingClass rules, boolean bridge) {
            collapses.put(impact, rules);
            if (!bridge) return;
            var board = getGame().getBoard(impact.boardId());
            var span = originalBridgeSpan(impact);
            long lost = span.stream().filter(cell -> collapses.containsKey(cell)
                  || !board.getHex(cell.coords()).containsTerrain(Terrains.BRIDGE)).count();
            if (lost * 2 > span.size()) {
                for (var cell : span) {
                    if (board.getHex(cell.coords()).containsTerrain(Terrains.BRIDGE)) collapses.putIfAbsent(cell, rules);
                }
            }
        }

        private void collapseImmediately(BoardLocation impact, SupportBuildingClass rules, boolean bridge) {
            var immediate = new LinkedHashMap<BoardLocation, SupportBuildingClass>();
            appendUrbanCollapse(immediate, impact, rules, bridge);
            resolveUrbanCollapses(immediate);
        }

        private Set<BoardLocation> originalBridgeSpan(BoardLocation impact) {
            var game = getGame();
            if (game.getVictoryContext() == null) game.setVictoryContext(new HashMap<>());
            var saved = game.getVictoryContext();
            var history = new ArrayList<List<Integer>>();
            if (saved.get(URBAN_BRIDGE_SPANS) instanceof List<?> rows) {
                for (var value : rows) {
                    if (!(value instanceof List<?> row) || row.isEmpty()) continue;
                    var coordinates = new ArrayList<Integer>();
                    for (var field : row) {
                        if (field instanceof Integer number) coordinates.add(number);
                    }
                    if (coordinates.size() != row.size() || coordinates.size() % 2 != 1) continue;
                    history.add(coordinates);
                    if (coordinates.getFirst() != impact.boardId()) continue;
                    var span = new LinkedHashSet<BoardLocation>();
                    for (int i = 1; i < coordinates.size(); i += 2) {
                        span.add(BoardLocation.of(new Coords(coordinates.get(i), coordinates.get(i + 1)), impact.boardId()));
                    }
                    if (span.contains(impact)) return span;
                }
            }

            var board = game.getBoard(impact.boardId());
            var span = new LinkedHashSet<BoardLocation>();
            var frontier = new java.util.ArrayDeque<BoardLocation>();
            frontier.add(impact);
            span.add(impact);
            while (!frontier.isEmpty()) {
                var cell = frontier.removeFirst();
                var terrain = board.getHex(cell.coords()).getTerrain(Terrains.BRIDGE);
                for (int direction = 0; direction < 6; direction++) {
                    if ((terrain.getExits() & (1 << direction)) == 0) continue;
                    var next = BoardLocation.of(cell.coords().translated(direction), impact.boardId());
                    var nextHex = board.getHex(next.coords());
                    if (nextHex != null && nextHex.containsTerrain(Terrains.BRIDGE) && span.add(next)) frontier.add(next);
                }
            }
            var coordinates = new ArrayList<Integer>();
            coordinates.add(impact.boardId());
            for (var cell : span) {
                coordinates.add(cell.coords().getX());
                coordinates.add(cell.coords().getY());
            }
            history.add(coordinates);
            saved.put(URBAN_BRIDGE_SPANS, history);
            return span;
        }

        void resolveBombingCollapses() {
            var bombingCollapses = pendingUrbanCollapses();
            if (bombingCollapses.isEmpty()) return;
            resolveUrbanCollapses(bombingCollapses);
            getGame().getVictoryContext().remove(URBAN_COLLAPSE);
        }

        static int interiorCollapseDamage(Entity unit, SupportBuildingClass type, int height,
              boolean bridge, boolean garage, double gravity) {
            // MegaMek height is the top level relative to the base. Both levels count.
            int occupiedHeight = unit.getElevation() + unit.getHeight() + 1;
            if (unit instanceof BattleArmor || unit instanceof BattlefieldSupportAsset || garage && unit instanceof Tank) {
                occupiedHeight = 1;
            }
            int levels = bridge ? 1 : Math.max(0, height - occupiedHeight);
            if (type == SupportBuildingClass.CIVILIAN) return 5 * levels;
            return (int) Math.ceil(type.threshold / 2.0 * levels * gravity);
        }

        static int collapseDamage(Entity unit, SupportBuildingClass type, int height, int ground,
              boolean bridge, boolean garage, double gravity) {
            boolean vehicle = unit instanceof Tank || unit instanceof BattlefieldSupportAsset asset
                  && asset.getAssetType() == BFSAssetType.VEHICLE;
            boolean armor = unit instanceof BattleArmor || unit instanceof BattlefieldSupportAsset asset
                  && asset.getAssetType() == BFSAssetType.BATTLE_ARMOR;
            if (unit.getElevation() == height) return Math.max(0, height - ground) * 10;
            if (type == SupportBuildingClass.CIVILIAN) {
                if (bridge || garage && vehicle) type = SupportBuildingClass.LIGHT;
                else if (!armor || height < 4) return 0;
            }
            return interiorCollapseDamage(unit, type, height, bridge, garage, gravity);
        }

        private void resolveUrbanCollapses(Map<BoardLocation, SupportBuildingClass> collapses) {
            for (var entry : collapses.entrySet()) {
                var cell = entry.getKey();
                var board = getGame().getBoard(cell.boardId());
                var hex = board.getHex(cell.coords());
                boolean bridge = hex.containsTerrain(Terrains.BRIDGE);
                if (!bridge && !hex.containsTerrain(Terrains.BUILDING)) continue;
                int height = hex.terrainLevel(bridge ? Terrains.BRIDGE_ELEV : Terrains.BLDG_ELEV);
                int ground = hex.containsTerrain(Terrains.WATER) ? -hex.terrainLevel(Terrains.WATER) : 0;
                boolean civilian = entry.getValue() == SupportBuildingClass.CIVILIAN;
                boolean garage = urbanMarker(hex, "garage");
                var occupants = getGame().getEntitiesVector().stream()
                      .filter(unit -> !unit.isDestroyed() && unit.getBoardId() == cell.boardId()
                            && cell.coords().equals(unit.getPosition()) && unit.getElevation() <= height)
                      .sorted(java.util.Comparator.comparingInt(Entity::getElevation)).toList();
                var roofMeks = new ArrayList<Entity>();
                for (var unit : occupants) {
                    if (unit instanceof Mek && unit.getElevation() == height) {
                        roofMeks.add(unit);
                        continue;
                    }
                    boolean infantry = unit.isConventionalInfantry() || unit instanceof BattlefieldSupportAsset asset
                          && asset.getAssetType() == BFSAssetType.CONV_INFANTRY;
                    if (infantry) {
                        boolean motorized = unit.getMovementMode() == EntityMovementMode.INF_MOTORIZED
                              || unit instanceof ConvInfantry infantryUnit && infantryUnit.isMechanized();
                        boolean outside = motorized && !garage && unit.getElevation() < height;
                        if (!civilian || bridge || !outside) addReport(destroyEntity(unit, "structure collapse"));
                        continue;
                    }
                    if (unit instanceof BattlefieldSupportAsset asset && asset.getAssetType() == BFSAssetType.EMPLACEMENT
                          && urbanMarker(hex, "turret")) {
                        addReport(destroyEntity(unit, "turret destroyed"));
                        continue;
                    }
                    int damage = collapseDamage(unit, entry.getValue(), height, ground, bridge, garage,
                          getGame().getPlanetaryConditions().getGravity());
                    if (unit.getElevation() == height) unit.setElevation(ground);
                    while (damage > 0) {
                        int group = Math.min(5, damage);
                        var hit = unit.rollHitLocation(ToHitData.HIT_NORMAL, ToHitData.SIDE_FRONT);
                        hit.setGeneralDamageType(HitDamageType.DAMAGE_PHYSICAL_NONATTACK);
                        addReport(damageEntity(unit, hit, group, false, DamageType.NONE, false, false));
                        damage -= group;
                    }
                    entityUpdate(unit.getId());
                }
                if (roofMeks.isEmpty()) {
                    board.collapseBuilding(cell.coords());
                } else {
                    int structure = bridge ? Terrains.BRIDGE : Terrains.BUILDING;
                    var fallStructure = new BuildingTerrain(cell.coords(), board, structure, BasementType.NONE) {
                        @Override public int getPhaseCF(Coords ignored) { return 0; }
                        @Override public int getCollapsedHexCount() { return 0; }
                    };
                    fallStructure.setBoardId(cell.boardId());
                    collapseBuilding(fallStructure, Map.of(cell, roofMeks), cell.coords(), getMainPhaseReport());
                }
                board.getHex(cell.coords()).removeTerrain(Terrains.FIRE);
                var saved = getGame().getVictoryContext();
                if (saved != null && Boolean.TRUE.equals(saved.remove(urbanSmokeKey(cell)))
                      && board.getHex(cell.coords()).terrainLevel(Terrains.SMOKE) == 1) {
                    board.getHex(cell.coords()).removeTerrain(Terrains.SMOKE);
                }
                if (civilian && height < 4) board.getHex(cell.coords()).removeTerrain(Terrains.RUBBLE);
                sendChangedHex(cell.coords(), cell.boardId());
            }
        }

        private void applyBombingGroups(SupportStrikeCard card, Entity target, int groups, int side) {
            int damage = target instanceof BattlefieldSupportAsset asset && (asset.getAssetType() == BFSAssetType.CONV_INFANTRY
                  || asset.getAssetType() == BFSAssetType.BATTLE_ARMOR) ? 10 : 5;
            addReport(supportReport(target, card.title + " applies " + groups + " groups of " + damage
                  + " to " + target.getShortName() + "."));
            for (int group = 0; group < groups; group++) {
                var hit = target.rollHitLocation(ToHitData.HIT_NORMAL, side);
                applyStrikeDamage(target, hit, damage, side);
            }
        }

        private void applyStrikeDamage(Entity target, HitData hit, int damage, int side) {
            var board = getGame().getBoard(target.getBoardId());
            if (strikeWaterBlocks(board.getHex(target.getPosition()), target, hit.getLocation(), side)) {
                addReport(supportReport(target, target.getShortName() + ": water cover absorbs a " + damage + "-point group."));
                return;
            }
            addReport(damageEntity(target, hit, damage, false, DamageType.NONE, false, true));
        }

        private record Battery(int owner, int slot) {}
        private final Map<Battery, SupportStrikeCard> hostedArtillery = new LinkedHashMap<>();
        private SheetGrid artilleryGrid;

        private void installArtillery(int owner, List<SupportStrikeCard> strikes, Board board, BoardLayout layout) {
            artilleryGrid = SheetGrid.of(board, layout);
            int slot = 0;
            for (var card : strikes) if (card.isHostedArtillery()) hostedArtillery.put(new Battery(owner, slot++), card);
        }

        private List<Battery> batteries(int owner) {
            return hostedArtillery.keySet().stream().filter(key -> key.owner() == owner).toList();
        }

        private boolean hasSpotting(int owner) {
            return batteries(owner).stream().anyMatch(key -> !Boolean.TRUE.equals(
                  getGame().getVictoryContext().get(artilleryKey(key, "resolved"))));
        }
        private static final String SMOKE_CONTEXT_PREFIX = "ttc.artillery.smoke.";

        private static final String ASSET_TAG_PREFIX = "ttc.asset.tag.";

        private String assetTagKey(int round, int unit) {
            return ASSET_TAG_PREFIX + round + "." + unit;
        }

        private AssetTagResult assetTagResult(int round, int unit) {
            var saved = getGame().getVictoryContext();
            if (saved == null || !(saved.get(assetTagKey(round, unit)) instanceof List<?> result)) return null;
            return new AssetTagResult(unit, (Integer) result.get(0), (Integer) result.get(1), (Integer) result.get(2),
                  (Boolean) result.get(3));
        }

        private boolean canAssetTag(Entity unit, int owner) {
            return unit instanceof BattlefieldSupportAsset asset && unit.getOwnerId() == owner && unit.isDeployed()
                  && unit.getPosition() != null && !unit.isDestroyed() && !unit.isOffBoard()
                  && asset.getSpecials().stream().anyMatch(special -> isSpecial(special.code(), "TAG"));
        }

        private boolean assetTagWindow() {
            return getGame().getPhase().isPreFiring() || openAerospacePhase();
        }

        private synchronized boolean assetTagBlocksFire() {
            if (!openAerospacePhase()) return false;
            int round = getGame().getRoundCount();
            return getGame().getEntitiesVector().stream().anyMatch(unit -> canAssetTag(unit, unit.getOwnerId())
                  && !unit.isDone() && assetTagResult(round, unit.getId()) == null);
        }

        private synchronized List<AssetTagOption> assetTagOptions(int owner, Set<Integer> visible) {
            var game = getGame();
            if (!assetTagWindow()) return List.of();
            int round = game.getRoundCount();
            var options = new ArrayList<AssetTagOption>();
            for (var unit : game.getEntitiesVector()) {
                if (!canAssetTag(unit, owner)) continue;
                var previous = assetTagResult(round, unit.getId());
                var targets = new LinkedHashMap<Integer, Integer>();
                if (previous == null && !unit.isDone()) {
                    for (var target : game.getEntitiesVector()) {
                        if (!visible.contains(target.getId())) continue;
                        var result = supportFireToHit(game, (BattlefieldSupportAsset) unit, target, true);
                        if (result != null && !result.cannotSucceed() && result.getValue() <= 12) {
                            targets.put(target.getId(), result.getValue());
                        }
                    }
                }
                options.add(new AssetTagOption(unit.getId(), unit.getShortName(), targets, previous));
            }
            return options;
        }

        private synchronized Reply declareAssetTag(int owner, AssetTagOrder order) {
            var game = getGame();
            if (!assetTagWindow() || order.round() != game.getRoundCount()) {
                return error(409, "Declare TAG before committing ranged fire.");
            }
            var unit = game.getEntity(order.unit());
            var target = order.target() == null ? null : game.getEntity(order.target());
            if (!canAssetTag(unit, owner)) return error(400, "Choose one of your deployed TAG Assets.");
            var prior = assetTagResult(order.round(), order.unit());
            if (prior != null) {
                return prior.target() == Objects.requireNonNullElse(order.target(), Entity.NONE) ? new Reply(200, prior) : error(409, "This Asset already used TAG this round.");
            }
            if (unit.isDone()) return error(409, "This Asset can no longer designate a target.");
            if (order.target() == null) {
                game.getVictoryContext().put(assetTagKey(order.round(), order.unit()),
                      new ArrayList<>(List.of(Entity.NONE, 0, 0, false)));
                return new Reply(202, new AssetTagResult(unit.getId(), Entity.NONE, 0, 0, false));
            }
            var result = supportFireToHit(game, (BattlefieldSupportAsset) unit, target, true);
            if (result == null || result.cannotSucceed() || result.getValue() > 12) return error(400, "Choose a visible target in TAG range.");
            int roll = Compute.d6(2);
            int needed = result.getValue();
            boolean hit = roll >= needed;
            game.getVictoryContext().put(assetTagKey(order.round(), order.unit()),
                  new ArrayList<>(List.of(order.target(), roll, needed, hit)));
            game.addTagInfo(new megamek.common.TagInfo(unit.getId(), target.getTargetType(), target, !hit));
            if (hit) {
                target.setTaggedBy(unit.getId());
                unit.setSpotting(true);
                unit.setSpotTargetId(target.getId());
            }
            addReport(supportReport(unit, unit.getShortName() + " TAG against " + target.getShortName()
                  + " rolled " + roll + " against " + needed + (hit ? " and hit." : " and missed.")));
            return new Reply(202, new AssetTagResult(unit.getId(), target.getId(), roll, needed, hit));
        }

        private boolean allowedEmplacement(int owner, int boardId, Coords position) {
            var game = getGame();
            var board = game.getBoard(boardId);
            var opponents = game.getPlayersList().stream().filter(player -> opponents(owner, player.getId())).toList();
            boolean reserved = game.getEntitiesVector().stream().filter(unit -> popup(unit) && !unit.isDestroyed()
                  && (unit.getOwnerId() == owner || unit.getPosition() != null))
                  .anyMatch(unit -> Objects.equals(popupLocation(unit), BoardLocation.of(position, boardId)));
            return !reserved && !opponents.isEmpty() && position.allAtDistanceOrLess(6).stream().filter(board::contains)
                  .noneMatch(hex -> opponents.stream().anyMatch(player -> board.isLegalDeployment(hex, player)));
        }

        private static final String ARTILLERY_SPOT_PREFIX = "ttc.artillery.spot.";

        private String spotKey(int owner, int unit, int round) {
            return ARTILLERY_SPOT_PREFIX + round + "." + owner + "." + unit;
        }

        private List<?> artillerySpot(int owner, int unit, int round) {
            var saved = getGame().getVictoryContext();
            if (saved == null) return List.of();
            return saved.get(spotKey(owner, unit, round)) instanceof List<?> record ? record : List.of();
        }

        private boolean eligibleArtillerySpotter(Entity unit, int owner) {
            return (unit instanceof BattlefieldSupportAsset || unit instanceof Mek || unit instanceof Tank || unit instanceof Infantry)
                  && unit.getOwnerId() == owner && unit.isDeployed() && unit.getPosition() != null
                  && !unit.isDestroyed() && !unit.isOffBoard() && unit.getBoardId() == bombingBoard
                  && unit.getCrew() != null && unit.getCrew().isActive() && !unit.isShutDown();
        }

        private synchronized List<ArtillerySpotter> artillerySpotters(int owner) {
            if (!hasSpotting(owner) || !openAerospacePhase()) return List.of();
            int round = getGame().getRoundCount();
            return getGame().getEntitiesVector().stream().filter(unit -> eligibleArtillerySpotter(unit, owner))
                  .filter(unit -> !unit.isDone() || !artillerySpot(owner, unit.getId(), round).isEmpty())
                  .map(unit -> {
                      var spot = artillerySpot(owner, unit.getId(), round);
                      return new ArtillerySpotter(unit.getId(), unit.getShortName(), spot.isEmpty() ? null
                            : new PathHex((Integer) spot.get(0), (Integer) spot.get(1)));
                  }).toList();
        }

        private synchronized Reply declareArtillerySpot(int owner, ArtillerySpotOrder order) {
            var game = getGame();
            if (order.round() != game.getRoundCount() || !openAerospacePhase() || !hasSpotting(owner)) {
                return error(409, "Artillery spotting is unavailable.");
            }
            var unit = game.getEntity(order.unit());
            if (!eligibleArtillerySpotter(unit, owner)) return error(400, "Choose one of your eligible deployed units.");
            var old = artillerySpot(owner, order.unit(), order.round());
            if (!old.isEmpty()) {
                return Objects.equals(old.get(0), order.x()) && Objects.equals(old.get(1), order.y())
                      ? new Reply(200, order) : error(409, "This Asset has already chosen its spotting hex.");
            }
            if (unit.isDone() || supportFire.containsKey(order.unit())) {
                return error(409, "Choose the spotting hex before committing the unit's fire.");
            }
            var board = game.getBoard(bombingBoard);
            var coords = new Coords(order.x(), order.y());
            if (!board.contains(coords) || !seesArtilleryHex(unit, coords)) {
                return error(400, "The spotter needs line of sight to the chosen hex.");
            }
            game.getVictoryContext().put(spotKey(owner, order.unit(), order.round()),
                  new ArrayList<>(List.of(order.x(), order.y(), false)));
            return new Reply(202, order);
        }

        private megamek.common.HexTarget artilleryHex(Coords coords) {
            return new megamek.common.HexTarget(coords, getGame().getBoard(bombingBoard),
                  megamek.common.units.Targetable.TYPE_HEX_ARTILLERY);
        }

        private boolean seesArtilleryHex(Entity unit, Coords coords) {
            return LosEffects.calculateLOS(getGame(), unit, artilleryHex(coords)).canSee();
        }

        private synchronized megamek.common.actions.SpotAction conventionalArtillerySpotAction(int owner, int unit, boolean shooting) {
            int round = getGame().getRoundCount();
            var spot = artillerySpot(owner, unit, round);
            if (spot.isEmpty()) return null;
            if (shooting) {
                getGame().getVictoryContext().put(spotKey(owner, unit, round),
                      new ArrayList<>(List.of(spot.get(0), spot.get(1), true)));
            }
            var aim = new Coords((Integer) spot.get(0), (Integer) spot.get(1));
            return new megamek.common.actions.SpotAction(unit, artilleryHex(aim));
        }

        private int pairedArtillerySpotting(int owner, BoardLocation intended, int launchRound) {
            int best = 0;
            int round = getGame().getRoundCount();
            for (var unit : getGame().getEntitiesVector()) {
                if (!eligibleArtillerySpotter(unit, owner) || !seesArtilleryHex(unit, intended.coords())) continue;
                var launch = artillerySpot(owner, unit.getId(), launchRound);
                var arrival = artillerySpot(owner, unit.getId(), round);
                best = Math.max(best, artillerySpottingBonus(intended.coords(), launch, arrival));
            }
            return best;
        }

        private String artilleryKey(Battery battery, String field) {
            // Slot zero retains the original save-game keys.
            return "ttc.artillery." + battery.owner() + "." + (battery.slot() == 0 ? "" : battery.slot() + ".") + field;
        }

        private int strikeLaunchesLeft(int owner) {
            int soloAir = airOrder != null && airOwner == owner && airOrder.round() == getGame().getRoundCount() ? 1 : 0;
            return Math.max(0, 3 - soloAir - strafeOrders.getOrDefault(owner, List.of()).size()
                  - hostedAirOrders.getOrDefault(owner, List.of()).size() - hostedArtilleryLaunches(owner));
        }

        private int hostedArtilleryLaunches(int owner) {
            return (int) batteries(owner).stream().filter(key -> Objects.equals(
                  getGame().getVictoryContext().get(artilleryKey(key, "launchRound")), getGame().getRoundCount())).count();
        }

        private Map<Integer,Integer> sheetCounts(int owner) {
            var counts = new HashMap<Integer,Integer>();
            for (var key : batteries(owner)) for (var cell : hostedArtilleryHexes(key))
                counts.merge(artilleryGrid.sheet(cell), 1, Integer::sum);
            return counts;
        }

        private List<PathHex> hostedArtilleryHexes(Battery battery) {
            var stored = getGame().getVictoryContext().get(artilleryKey(battery, "designated"));
            if (!(stored instanceof List<?> values)) return List.of();
            var result = new ArrayList<PathHex>();
            for (int i = 0; i + 1 < values.size(); i += 2) {
                result.add(new PathHex((Integer) values.get(i), (Integer) values.get(i + 1)));
            }
            return result;
        }

        private boolean requiresArtilleryPredesignation(Battery battery) {
            var card = hostedArtillery.get(battery);
            return card != null && card.copperheadGroups() == 0 && hostedArtilleryHexes(battery).isEmpty();
        }

        private ArtilleryInventory hostedArtilleryInventory(Battery battery) {
            var card = hostedArtillery.get(battery);
            int owner = battery.owner();
            var designated = hostedArtilleryHexes(battery);
            boolean setup = battery.equals(batteries(owner).stream().filter(this::requiresArtilleryPredesignation).findFirst().orElse(null));
            boolean available = !getGame().getVictoryContext().containsKey(artilleryKey(battery, "launchRound"));
            List<PathHex> legal = List.of();
            if (setup && getGame().getPhase().isDeployment()) {
                var board = getGame().getBoard(bombingBoard);
                var counts = sheetCounts(owner);
                var used = new HashSet<PathHex>();
                for (var key : batteries(owner)) used.addAll(hostedArtilleryHexes(key));
                legal = new ArrayList<>();
                for (int x = 0; x < board.getWidth(); x++) {
                    for (int y = 0; y < board.getHeight(); y++) {
                        var cell = new PathHex(x, y);
                        if (board.getHex(x, y) != null && !used.contains(cell)
                              && counts.getOrDefault(artilleryGrid.sheet(cell), 0) < 5) legal.add(cell);
                    }
                }
            }
            var saved = getGame().getVictoryContext();
            Integer due = saved.get(artilleryKey(battery, "launchRound")) instanceof Integer launch
                  && !Boolean.TRUE.equals(saved.get(artilleryKey(battery, "resolved")))
                  ? artilleryArrivalRound(launch, saved.get(artilleryKey(battery, "arrivalRound"))) : null;
            return new ArtilleryInventory(card.title, available, available && !requiresArtilleryPredesignation(battery)
                  && openAerospacePhase() && strikeLaunchesLeft(owner) > 0 && !aerospaceLocked.contains(owner),
                  designated.isEmpty() ? null : designated.getFirst(), setup && getGame().getPhase().isDeployment(),
                  designated, false, legal, card.copperheadGroups() > 0, due, battery.slot(), artilleryGrid.quota());
        }

        private Reply setHostedArtilleryTargets(Battery battery, List<PathHex> cells) {
            var inventory = hostedArtilleryInventory(battery);
            if (!inventory.setupRequired()) return error(409, "Artillery predesignation is unavailable.");
            if (cells == null || cells.size() != inventory.quota()) return error(400, "Choose " + inventory.quota() + " distinct artillery hexes.");
            var counts = sheetCounts(battery.owner());
            var legal = new HashSet<>(inventory.legalHexes());
            var stored = new ArrayList<Integer>();
            for (var cell : cells) {
                if (cell == null || !legal.remove(cell) || counts.merge(artilleryGrid.sheet(cell), 1, Integer::sum) > 5)
                    return error(400, "Choose unused playable hexes, at most five per map sheet.");
                stored.add(cell.x());
                stored.add(cell.y());
            }
            getGame().getVictoryContext().put(artilleryKey(battery, "designated"), stored);
            return new Reply(200, hostedArtilleryInventory(battery));
        }

        private Reply declareHostedArtillery(Battery battery, ArtilleryOrder order) {
            var game = getGame();
            var saved = game.getVictoryContext();
            for (var other : batteries(battery.owner())) {
                if (!other.equals(battery) && order.id().equals(saved.get(artilleryKey(other, "id"))))
                    return error(409, "This order ID already identifies another Strike.");
            }
            if (order.id().equals(saved.get(artilleryKey(battery, "id")))) {
                boolean same = Objects.equals(saved.get(artilleryKey(battery, "launchRound")), order.round())
                      && Objects.equals(saved.get(artilleryKey(battery, "x")), order.x())
                      && Objects.equals(saved.get(artilleryKey(battery, "y")), order.y());
                return same ? new Reply(200, order) : error(409, "This order ID already identifies another Strike.");
            }
            if (!hostedArtilleryInventory(battery).canDeclare() || order.round() != game.getRoundCount()) {
                return error(409, "Declare an available artillery Strike during Ranged Attack.");
            }
            var board = game.getBoard(bombingBoard);
            if (board.getHex(order.x(), order.y()) == null) return error(400, "Choose a playable target hex.");
            saved.put(artilleryKey(battery, "launchRound"), order.round());
            saved.put(artilleryKey(battery, "arrivalRound"), order.round() + 1);
            saved.put(artilleryKey(battery, "x"), order.x());
            saved.put(artilleryKey(battery, "y"), order.y());
            saved.put(artilleryKey(battery, "id"), order.id());
            return new Reply(202, order);
        }

        static int artilleryArrivalRound(int launchRound, Object savedArrival) {
            return savedArrival instanceof Integer arrival ? arrival : launchRound + 1;
        }

        private void resolveHostedArtillery() {
            var game = getGame();
            int round = game.getRoundCount();
            var saved = game.getVictoryContext();
            var board = game.getBoard(bombingBoard);
            for (var entry : hostedArtillery.entrySet()) {
                var battery = entry.getKey();
                int owner = battery.owner();
                if (!(saved.get(artilleryKey(battery, "launchRound")) instanceof Integer launch)
                      || Boolean.TRUE.equals(saved.get(artilleryKey(battery, "resolved")))) continue;
                var card = entry.getValue();
                var hex = new PathHex((Integer) saved.get(artilleryKey(battery, "x")), (Integer) saved.get(artilleryKey(battery, "y")));
                var intended = BoardLocation.of(new Coords(hex.x(), hex.y()), bombingBoard);
                boolean auto = card.copperheadGroups() == 0 && hostedArtilleryHexes(battery).contains(hex);
                int arrival = artilleryArrivalRound(launch, saved.get(artilleryKey(battery, "arrivalRound")));
                if (launch == round) {
                    addReport(artilleryReport(card.title + " Strike launched"
                          + (auto ? " at predesignated hex " + intended.coords().getBoardNum() : "")
                          + (arrival == round ? "; arrives this round." : "; arrives in round " + arrival + ".")));
                }
                if (round < arrival) continue;
                saved.put(artilleryKey(battery, "resolved"), true);
                if (card.copperheadGroups() > 0) {
                    resolveCopperhead(card, owner, intended, arrival);
                    continue;
                }
                int needed = auto ? 8 : 8 - pairedArtillerySpotting(owner, intended, launch);
                int roll = auto ? 8 : Compute.d6(2);
                int scatter = Math.max(0, needed - roll);
                var impact = scatter == 0 ? java.util.Optional.of(intended)
                      : supportScatter(intended, Compute.d6(), scatter, cell -> true, cell -> board.contains(cell.coords()));
                if (impact.isEmpty()) {
                    addReport(artilleryReport(card.title + " scattered off the board."));
                    continue;
                }
                var actual = impact.get();
                addReport(artilleryReport(card.title + " Strike impacts " + actual.coords().getBoardNum()
                      + (auto ? " (predesignated auto-hit)." : " (rolled " + roll + " against " + needed + ").")));
                clearMinesAtImpact(actual.coords(), "Artillery");
                var smoke = card.smokeType();
                if (smoke != null) {
                    for (var cell : smoke.footprint(actual, point -> board.contains(point.coords()))) {
                        queueHostedSmoke(cell, round);
                    }
                } else {
                    resolveArtilleryDamage(card, board, intended, actual, scatter, false);
                }
            }
        }

        static boolean copperheadTagQualifies(int tagRound, int arrivalRound, boolean hit, boolean friendly,
                                               BoardLocation target, BoardLocation aim) {
            return tagRound == arrivalRound && hit && friendly && aim.equals(target);
        }

        private void resolveCopperhead(SupportStrikeCard card, int owner, BoardLocation aim, int arrivalRound) {
            var game = getGame();
            var player = game.getPlayer(owner);
            int round = game.getRoundCount();
            var eligible = new TreeSet<Integer>();
            for (var tag : game.getTagInfo()) {
                if (tag.targetType != megamek.common.units.Targetable.TYPE_ENTITY || tag.target == null) continue;
                var spotter = game.getEntity(tag.attackerId);
                var tagged = game.getEntity(tag.target.getId());
                if (spotter == null || spotter.getOwner() == null || tagged == null || tagged.getPosition() == null) continue;
                var location = BoardLocation.of(tagged.getPosition(), tagged.getBoardId());
                if (copperheadTagQualifies(round, arrivalRound, !tag.missed,
                      !spotter.getOwner().isEnemyOf(player), location, aim)) eligible.add(tagged.getId());
            }
            // Custom Asset TAG results also survive a checkpoint taken after Pre-Firing.
            for (var spotter : game.getEntitiesVector()) {
                if (spotter.getOwner() == null) continue;
                var tag = assetTagResult(arrivalRound, spotter.getId());
                if (tag == null || tag.target() == Entity.NONE) continue;
                var tagged = game.getEntity(tag.target());
                if (tagged == null || tagged.getPosition() == null) continue;
                var location = BoardLocation.of(tagged.getPosition(), tagged.getBoardId());
                if (copperheadTagQualifies(round, arrivalRound, tag.hit(),
                      !spotter.getOwner().isEnemyOf(player), location, aim)) eligible.add(tagged.getId());
            }
            var hex = game.getBoard(aim.boardId()).getHex(aim.coords());
            var target = eligible.stream().map(game::getEntity)
                  .filter(unit -> !unit.isDestroyed() && bombingBlastReaches(hex, unit)).findFirst().orElse(null);
            if (target == null) {
                addReport(artilleryReport(card.title + " arrived at " + aim.coords().getBoardNum() + " without an arrival-round TAG hit."));
                return;
            }
            int roll = Compute.d6(2);
            addReport(artilleryReport(card.title + " Strike impacts " + aim.coords().getBoardNum()
                  + " (rolled " + roll + " against 4)."));
            clearMinesAtImpact(aim.coords(), "Artillery");
            if (roll >= 4) {
                int side = Compute.d6(2) == 12 ? ToHitData.SIDE_REAR : ToHitData.SIDE_FRONT;
                applyBombingGroups(card, target, card.copperheadGroups(), side);
                return;
            }
            checkBombingStructure(aim, hex, 5);
            var occupants = game.getEntitiesVector().stream().filter(unit -> !unit.isDestroyed()
                  && unit.getBoardId() == aim.boardId() && aim.coords().equals(unit.getPosition())
                  && bombingBlastReaches(hex, unit)).toList();
            for (var unit : occupants) {
                int side = Compute.d6(2) == 12 ? ToHitData.SIDE_REAR : ToHitData.SIDE_FRONT;
                applyBombingGroups(card, unit, 1, side);
            }
        }

        @Override
        public Vector<Integer> artilleryDamageArea(Coords centre, int boardId, AmmoType ammo, int subjectId,
              Entity killer, DamageFalloff falloff, boolean flak, int altitude, Vector<Report> reports, boolean asfFlak) {
            if (!flak && boardId == bombingBoard && ammo != null
                  && ammo.getAmmoType().getCategory() == AmmoType.AmmoTypeEnum.LONG_TOM.getCategory()
                  && getGame().getBoard(boardId).contains(centre)) {
                clearMinesAtImpact(centre, "Artillery");
            }
            return super.artilleryDamageArea(centre, boardId, ammo, subjectId, killer, falloff, flak, altitude, reports, asfFlak);
        }

        private void clearMinesAtImpact(Coords impact, String source) {
            var coords = new PathHex(impact.getX(), impact.getY());
            var owners = boughtMines.keySet().stream().filter(owner -> mineInventories(owner).stream()
                  .anyMatch(mine -> mine.remaining() > 0 && coords.equals(mine.knownHex()))).toList();
            boolean cleared = false;
            for (int owner : owners) if (Compute.d6(2) >= 5) cleared = true;
            if (!cleared) return;
            removeMinesAt(impact);
            addReport(artilleryReport(source + " cleared minefields at " + impact.getBoardNum() + "."));
        }

        static boolean artilleryBlastReaches(Hex hex, Entity unit, boolean roof) {
            if (!roof) return bombingBlastReaches(hex, unit);
            int height = hex.terrainLevel(Terrains.BLDG_ELEV);
            return height > 0 && (unit.getElevation() == height || unit.getElevation() == height + 1);
        }

        private void resolveArtilleryDamage(SupportStrikeCard card, Board board, BoardLocation intended,
                                              BoardLocation impact, int scatter, boolean roof) {
            int[] profile = switch (card) {
                case THUMPER -> new int[] {3, 1};
                case LONG_TOM -> new int[] {5, 3, 1};
                default -> new int[] {4, 2};
            };
            for (var coords : impact.coords().allAtDistanceOrLess(profile.length - 1)) {
                var hex = board.getHex(coords);
                if (hex == null) continue;
                int band = impact.coords().distance(coords);
                int groups = profile[band];
                checkBombingStructure(BoardLocation.of(coords, impact.boardId()), hex, groups * 5);
                var recipients = getGame().getEntitiesVector().stream().filter(unit -> !unit.isDestroyed()
                      && unit.getBoardId() == impact.boardId() && coords.equals(unit.getPosition())
                      && artilleryBlastReaches(hex, unit, roof && band == 0)).toList();
                for (var unit : recipients) {
                    int side = band == 0 && scatter == 0 ? (Compute.d6(2) == 12 ? ToHitData.SIDE_REAR : ToHitData.SIDE_FRONT)
                          : unit.sideTable(band == 0 ? intended.coords() : impact.coords());
                    applyBombingGroups(card, unit, groups, side);
                }
            }
        }

        private void queueHostedSmoke(BoardLocation cell, int round) {
            var key = SMOKE_CONTEXT_PREFIX + cell.coords().getX() + "." + cell.coords().getY();
            var saved = getGame().getVictoryContext();
            var prior = saved.get(key);
            var hex = getGame().getBoard(cell.boardId()).getHex(cell.coords());
            if (prior instanceof List<?> data && (Integer) data.get(1) == 2
                  || hex.terrainLevel(Terrains.SMOKE) >= 2) return;
            int underlying = prior instanceof List<?> data ? (Integer) data.get(2)
                  : Math.max(0, hex.terrainLevel(Terrains.SMOKE));
            saved.put(key, new ArrayList<>(List.of(round, 0, underlying)));
        }

        private void updateHostedSmoke(boolean end) {
            if (hostedArtillery.isEmpty() || getGame().getVictoryContext() == null) return;
            var game = getGame();
            var saved = game.getVictoryContext();
            int round = game.getRoundCount();
            var board = game.getBoard(bombingBoard);
            var keys = saved.keySet().stream().filter(key -> key.startsWith(SMOKE_CONTEXT_PREFIX)).toList();
            for (var key : keys) {
                if (!(saved.get(key) instanceof List<?> data)) continue;
                int started = (Integer) data.get(0);
                int level = (Integer) data.get(1);
                int underlying = (Integer) data.get(2);
                int next = level;
                if (!end && level == 0) next = 2;
                if (end && level != 0 && round >= started + 2) next = 0;
                else if (end && level == 2 && round >= started + 1) next = 1;
                if (next == level) continue;
                var fields = key.substring(SMOKE_CONTEXT_PREFIX.length()).split("[.]");
                var coords = new Coords(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]));
                var hex = board.getHex(coords);
                int current = Math.max(0, hex.terrainLevel(Terrains.SMOKE));
                if (level == 0 && current >= 2) {
                    saved.remove(key);
                    continue;
                }
                if (level == 0 || current == Math.max(level, underlying)) {
                    hex.removeTerrain(Terrains.SMOKE);
                    int effective = Math.max(next, underlying);
                    if (effective > 0) hex.addTerrain(new megamek.common.units.Terrain(Terrains.SMOKE, effective));
                    sendChangedHex(coords, bombingBoard);
                }
                if (next == 0) saved.remove(key);
                else saved.put(key, new ArrayList<>(List.of(started, next, underlying)));
            }
        }

        void configureArtillery(int owner, int boardId, BoardLocation fixtureHex) {
            artilleryOwner = owner;
            artilleryBoard = boardId;
            artilleryPredesignated = Set.of(fixtureHex);
            artilleryOrders = new SupportStrikeOrders(List.of(
                  new SupportStrikePurchase("thumper", owner, 1, SupportStrikeKind.ARTILLERY)));
        }

        private synchronized boolean hostedArtillerySetupPending() {
            return getGame().getPhase().isDeployment() && hostedArtillery.keySet().stream()
                  .anyMatch(this::requiresArtilleryPredesignation);
        }

        private synchronized boolean needsArtillerySetup(int owner) {
            return getGame().getPhase().isDeployment() && batteries(owner).stream().anyMatch(this::requiresArtilleryPredesignation);
        }

        private synchronized Reply setArtilleryTargets(int owner, ArtillerySetup order) {
            var key = new Battery(owner, order.slot());
            return hostedArtillery.containsKey(key) ? setHostedArtilleryTargets(key, order.hexes())
                  : error(409, "Artillery predesignation is unavailable.");
        }

        private synchronized List<ArtilleryInventory> artilleryCards(int owner) {
            var keys = batteries(owner);
            if (!keys.isEmpty()) return keys.stream().map(this::hostedArtilleryInventory).toList();
            if (artilleryOrders == null || owner != artilleryOwner) return List.of();
            var hexes = artilleryPredesignated.stream().map(location ->
                  new PathHex(location.coords().getX(), location.coords().getY())).toList();
            boolean available = artilleryReceipt == null;
            return List.of(new ArtilleryInventory("Thumper", available, available && getGame().getPhase().isFiring()
                  && closedFiringRound != getGame().getRoundCount() && !hexes.isEmpty(),
                  hexes.getFirst(), false, hexes, false, List.of(), false, null, 0, 5));
        }

        private synchronized Reply declareArtillery(int owner, ArtilleryOrder order) {
            var key = new Battery(owner, order.slot());
            if (hostedArtillery.containsKey(key)) return declareHostedArtillery(key, order);
            if (order.slot() != 0) return error(409, "Unknown artillery purchase.");
            if (artilleryOrders == null || owner != artilleryOwner) return error(403, "No Strike available.");
            if (artilleryReceipt != null && artilleryReceipt.id().equals(order.id())) {
                return artilleryReceipt.equals(order) ? new Reply(200, artilleryReceipt)
                      : error(409, "This order ID already identifies another Strike.");
            }
            var game = getGame();
            if (!game.getPhase().isFiring() || order.round() != game.getRoundCount()
                  || closedFiringRound == order.round()) return error(409, "Declare Strikes during Ranged Attack.");
            var target = BoardLocation.of(new Coords(order.x(), order.y()), artilleryBoard);
            var board = game.getBoard(target.boardId());
            if (board == null || board.getHex(target.coords()) == null) return error(400, "Choose a playable target hex.");
            if (!artilleryOrders.declare(game.getPhase(), order.round(), owner, "thumper", null, false, false)) {
                return error(409, "This Strike is already spent.");
            }
            artilleryReceipt = order;
            pendingArtillery = new PendingArtillery(order, owner, target, artilleryPredesignated.contains(target));
            return new Reply(202, order);
        }

        private static Report artilleryReport(String line) {
            var report = new Report(1230, Report.PUBLIC);
            report.add(line);
            return report;
        }

        private synchronized void resolveSupportArtillery() {
            if (artilleryOrders == null) return;
            var game = getGame();
            int round = game.getRoundCount();
            closedFiringRound = round;
            var strike = pendingArtillery;
            if (strike == null) return;
            if (strike.order().round() == round) {
                String destination = strike.predesignated() ? " at predesignated hex " + strike.target().coords().getBoardNum() : "";
                addReport(artilleryReport("Thumper Strike launched" + destination + "; arrives next round."));
                return;
            }
            pendingArtillery = null;
            var board = game.getBoard(strike.target().boardId());
            int roll = strike.predesignated() ? 8 : Compute.d6(2);
            int scatter = Math.max(0, 8 - roll);
            var impact = scatter == 0 ? java.util.Optional.of(strike.target())
                  : supportScatter(strike.target(), Compute.d6(), scatter, hex -> true,
                        hex -> board.getHex(hex.coords()) != null);
            if (impact.isEmpty()) {
                addReport(artilleryReport("Thumper Strike rolled " + roll + " against 8 and scattered off the board."));
                return;
            }
            var center = impact.get();
            addReport(artilleryReport("Thumper Strike impacts " + center.coords().getBoardNum()
                  + (strike.predesignated() ? " (predesignated auto-hit)." : " (rolled " + roll + " against 8).")));
            for (var unit : game.getEntitiesVector()) {
                if (unit.getPosition() == null || unit.isDestroyed() || unit.getBoardId() != center.boardId()) continue;
                var targetHex = board.getHex(unit.getPosition());
                if (targetHex != null && unit.getElevation() + unit.getHeight() < 0
                      && targetHex.containsTerrain(Terrains.WATER)) continue;
                int distance = unit.getPosition().distance(center.coords());
                if (distance > 1) continue;
                int groups = distance == 0 ? 3 : 1;
                int side = distance == 0 && scatter == 0
                      ? Compute.d6(2) == 12 ? ToHitData.SIDE_REAR : ToHitData.SIDE_FRONT
                      : unit.sideTable(distance == 0 ? strike.target().coords() : center.coords());
                addReport(supportReport(unit, "Thumper applies " + groups + " groups of 5 to " + unit.getShortName() + "."));
                for (int group = 0; group < groups; group++) {
                    var hit = unit instanceof BattlefieldSupportAsset ? new HitData(0)
                          : unit.rollHitLocation(ToHitData.HIT_NORMAL, side);
                    applyStrikeDamage(unit, hit, 5, side);
                }
            }
        }


        private static BFSArtilleryType assetArtilleryType(BattlefieldSupportAsset asset) {
            return asset.getSpecials().stream().filter(special -> isSpecial(special.code(), "Artillery"))
                  .map(special -> BFSArtilleryType.fromString(special.value()))
                  .filter(Objects::nonNull).findFirst().orElse(null);
        }

        private AssetArtilleryOption assetArtilleryOption(Entity unit) {
            if (!(unit instanceof BattlefieldSupportAsset asset) || unit.getPosition() == null
                  || unit.mpUsed != 0 || !getGame().getPhase().isFiring()) return null;
            var artillery = assetArtilleryType(asset);
            if (artillery == null) return null;
            var origin = unit.getPosition();
            var board = getGame().getBoard(unit.getBoardId());
            var hexes = origin.allAtDistanceOrLess(17).stream().filter(board::contains)
                  .filter(hex -> origin.distance(hex) >= 7 && arrowCanReach(origin, unit.getFacing(), hex))
                  .map(hex -> new PathHex(hex.getX(), hex.getY())).toList();
            var roofs = hexes.stream().filter(cell -> board.getHex(new Coords(cell.x(), cell.y()))
                  .containsTerrain(Terrains.BLDG_ELEV)).toList();
            return new AssetArtilleryOption(unit.getId(), unit.getShortName(), artillery.displayName(), hexes, false, roofs);
        }

        private ToHitData structureShot(BattlefieldSupportAsset asset, Coords coords) {
            var game = getGame();
            var board = game.getBoard(asset.getBoardId());
            int distance = asset.getPosition().distance(coords);
            var range = asset.getRange();
            var hex = board.getHex(coords);
            if (supportInfantry(asset) || asset.getDamage() == null || asset.getDamage().hits() < 1
                  || distance == 0 || range == null || distance > range.longRange()
                  || hex == null || !bombingStructure(hex)
                  || supportHas(asset, "NoTurret") && !ComputeArc.isInArc(asset.getPosition(), asset.getFacing(), coords, Compute.ARC_FORWARD)) return null;
            var target = new HexTarget(coords, board, Targetable.TYPE_HEX_CLEAR);
            var los = LosEffects.calculateLOS(game, asset, target);
            if (!los.canSee()) return null;
            if (distance == 1) return new ToHitData(2, "Adjacent structure");
            var result = new ToHitData(asset.isVeteranCrew() ? asset.getVeteranSkill() : asset.getSkill(), "Asset skill");
            result.addModifier(-4, "immobile structure");
            if (distance > range.mediumRange()) result.addModifier(4, "long range");
            else if (distance > range.shortRange()) result.addModifier(2, "medium range");
            result.append(los.losModifiers(game));
            if (!supportHas(asset, "Night")) result.append(AbstractAttackAction.nightModifiers(game, target, null, asset, true));
            return result;
        }

        private synchronized List<AssetArtilleryOption> assetHexOptions(Entity unit) {
            if (!(unit instanceof BattlefieldSupportAsset asset) || unit.getPosition() == null || !getGame().getPhase().isFiring()) {
                return List.of();
            }
            var options = new ArrayList<AssetArtilleryOption>();
            var artillery = assetArtilleryOption(unit);
            if (artillery != null && !artillery.legal().isEmpty()) options.add(artillery);
            if (!supportInfantry(asset) && asset.getRange() != null && asset.getRange().longRange() > 0) {
                var legal = asset.getPosition().allAtDistanceOrLess(asset.getRange().longRange()).stream().filter(coords -> {
                    var shot = structureShot(asset, coords);
                    return shot != null && !shot.cannotSucceed() && shot.getValue() <= 12;
                }).map(coords -> new PathHex(coords.getX(), coords.getY())).toList();
                if (!legal.isEmpty()) options.add(new AssetArtilleryOption(unit.getId(), unit.getShortName(), "Fire at structure", legal, true, List.of()));
            }
            return options;
        }

        private synchronized boolean queueAssetArtillery(int player, AssetArtilleryOrder order) {
            var game = getGame();
            var unit = game.getEntity(order.unit());
            var turn = game.getTurn();
            if (unit == null || turn == null || !turn.isValid(player, unit, game) || order.round() != game.getRoundCount()
                  || assetArtillery.containsKey(unit.getId()) || supportFire.containsKey(unit.getId())
                  || supportArrows.containsKey(unit.getId())) return false;
            var selected = new PathHex(order.x(), order.y());
            if (assetHexOptions(unit).stream().noneMatch(option -> option.structure() == order.structure()
                  && option.legal().contains(selected) && (!order.roof() || option.roofs().contains(selected)))) return false;
            assetArtillery.put(unit.getId(), order);
            if (!order.structure()) game.getVictoryContext().put(ARTILLERY_TMM_PREFIX + unit.getId(), order.round());
            return true;
        }

        private synchronized void resolveAssetArtillery() {
            var game = getGame();
            for (var order : assetArtillery.values()) {
                if (order.round() != game.getRoundCount()
                      || !(game.getEntity(order.unit()) instanceof BattlefieldSupportAsset gun)) continue;
                var board = game.getBoard(gun.getBoardId());
                var aim = BoardLocation.of(new Coords(order.x(), order.y()), board.getBoardId());
                if (order.structure()) {
                    var shot = structureShot(gun, aim.coords());
                    if (shot == null || shot.cannotSucceed() || shot.getValue() > 12) continue;
                    int perGroup = gun.getDamage().perHit();
                    int total = 0;
                    for (int group = 0; group < gun.getDamage().hits(); group++) {
                        if (shot.getValue() <= 2 || Compute.d6(2) >= shot.getValue()) total += perGroup;
                    }
                    addReport(supportReport(gun, gun.getShortName() + " deals " + total + " structural damage at "
                          + aim.coords().getBoardNum() + "."));
                    checkBombingStructure(aim, board.getHex(aim.coords()), total);
                    continue;
                }
                var type = assetArtilleryType(gun);
                if (type == null) continue;
                var card = switch (type) {
                    case THUMPER -> SupportStrikeCard.THUMPER;
                    case SNIPER -> SupportStrikeCard.SNIPER;
                    case LONG_TOM -> SupportStrikeCard.LONG_TOM;
                };
                int roll = Compute.d6(2);
                int distance = Math.ceilDiv(Math.max(0, 8 - roll), 2);
                var impact = distance == 0 ? Optional.of(aim) : supportScatter(aim, Compute.d6(), distance,
                      location -> ComputeArc.isInArc(gun.getPosition(), gun.getFacing(), location.coords(), Compute.ARC_FORWARD),
                      location -> board.contains(location.coords()));
                addReport(supportReport(gun, gun.getShortName() + " " + type.displayName() + " rolls " + roll + " against 8 "
                      + impact.map(site -> "and impacts " + site.coords().getBoardNum()).orElse("and scatters off the board") + "."));
                if (impact.isPresent()) {
                    clearMinesAtImpact(impact.get().coords(), "Artillery");
                    resolveArtilleryDamage(card, board, aim, impact.get(), distance, order.roof() && aim.equals(impact.get()));
                }
            }
            assetArtillery.clear();
        }

        private record SupportArrowOrder(int round, int attacker, int target, int launchers) {}

        static boolean arrowCanReach(Coords origin, int facing, Coords target) {
            return origin.distance(target) <= 17 && ComputeArc.isInArc(origin, facing, target, Compute.ARC_FORWARD);
        }

        private synchronized boolean canFireArrow(BattlefieldSupportAsset attacker, Entity target) {
            if (attacker.getPosition() == null || target == null || target.isDestroyed()
                  || target.getPosition() == null || attacker.getBoardId() != target.getBoardId()
                  || !attacker.isEnemyOf(target)
                  || !arrowCanReach(attacker.getPosition(), attacker.getFacing(), target.getPosition())) return false;
            var game = getGame();
            return game.getTagInfo().stream().anyMatch(tag -> {
                if (tag.missed || tag.targetType != Targetable.TYPE_ENTITY || tag.target == null
                      || tag.target.getId() != target.getId()) return false;
                var spotter = game.getEntity(tag.attackerId);
                return spotter != null && spotter.getOwner() != null && !attacker.getOwner().isEnemyOf(spotter.getOwner());
            });
        }

        private synchronized boolean queueSupportArrow(int player, int attackerId, int targetId, int launchers) {
            var game = getGame();
            var turn = game.getTurn();
            if (!game.getPhase().isFiring() || turn == null || turn.playerId() != player
                  || !(game.getEntity(attackerId) instanceof BattlefieldSupportAsset attacker)
                  || !turn.isValidEntity(attacker, game) || supportArrows.containsKey(attackerId)
                  || supportFire.containsKey(attackerId) || launchers < 1 || launchers > supportSpecialValue(attacker, "Arrow")
                  || !canFireArrow(attacker, game.getEntity(targetId))) return false;
            supportArrows.put(attackerId, new SupportArrowOrder(game.getRoundCount(), attackerId, targetId, launchers));
            return true;
        }

        private synchronized void resolveSupportArrows() {
            var game = getGame();
            for (var order : supportArrows.values()) {
                if (order.round() != game.getRoundCount()) continue;
                var attacker = game.getEntity(order.attacker());
                var target = game.getEntity(order.target());
                if (attacker == null || target == null || target.getPosition() == null) continue;
                for (int n = 0; n < order.launchers(); n++) {
                    Entity designated = target;
                    Integer roll = null;
                    if (attacker.getPosition() != null) {
                        var nemesis = game.getNemesisTargets(attacker, target.getPosition());
                        while (nemesis.hasMoreElements()) {
                            var decoy = nemesis.nextElement();
                            if (decoy.isDestroyed() || decoy.getBoardId() != target.getBoardId()
                                  || !arrowCanReach(attacker.getPosition(), attacker.getFacing(), decoy.getPosition())) continue;
                            int decoyRoll = Compute.d6(2);
                            addReport(supportReport(attacker, "Arrow IV follows a Nemesis pod on " + decoy.getShortName()
                                  + " and rolls " + decoyRoll + " against 4."));
                            if (decoyRoll >= 4) {
                                designated = decoy;
                                roll = decoyRoll;
                                break;
                            }
                        }
                    }
                    if (roll == null) roll = Compute.d6(2);
                    var position = designated.getPosition();
                    var board = game.getBoard(designated.getBoardId());
                    addReport(supportReport(attacker, attacker.getShortName() + " Arrow IV targets " + designated.getShortName()
                          + " at " + position.getBoardNum() + ". Rolled " + roll + " against 4."));
                    for (var unit : game.getEntitiesVector()) {
                        if (unit.isDestroyed() || unit.getBoardId() != designated.getBoardId()
                              || !position.equals(unit.getPosition()) || !bombingBlastReaches(board.getHex(position), unit)) continue;
                        int damage = roll >= 4 && unit == designated ? 20 : 5;
                        if (supportInfantryTarget(unit)) damage *= 2;
                        int side = attacker.getPosition() == null ? ToHitData.SIDE_FRONT : unit.sideTable(attacker.getPosition());
                        var hit = unit.rollHitLocation(ToHitData.HIT_NORMAL, side);
                        hit.setAttackerId(attacker.getId());
                        applyStrikeDamage(unit, hit, damage, side);
                    }
                    clearMinesAtImpact(position, "Arrow IV");
                }
            }
            supportArrows.clear();
        }

        private synchronized boolean hasIndirectAssets(int playerId) {
            var player = getGame().getPlayer(playerId);
            return player != null && getGame().getEntitiesVector().stream()
                  .anyMatch(unit -> unit instanceof BattlefieldSupportAsset asset && !asset.isDestroyed()
                        && asset.getOwner() != null && !asset.getOwner().isEnemyOf(player) && supportSpecialValue(asset, "IF") > 0);
        }

        private synchronized boolean queueIndirectSpot(int player, int spotterId, int targetId) {
            var game = getGame();
            var spotter = game.getEntity(spotterId);
            var target = game.getEntity(targetId);
            var turn = game.getTurn();
            if (!game.getPhase().isFiring() || !hasIndirectAssets(player) || turn == null || spotter == null || target == null
                  || spotter == target || !turn.isValid(player, spotter, game) || !spotter.isEnemyOf(target)
                  || spotter.getPosition() == null || target.getPosition() == null
                  || spotter.getBoardId() != target.getBoardId()
                  || !supportDirectLos(game, spotter, target, null).canSee()) return false;
            indirectSpots.put(spotterId, targetId);
            return true;
        }

        private synchronized ToHitData indirectAssetToHit(BattlefieldSupportAsset asset, Entity target) {
            if (target == null || target.isDestroyed() || asset.getPosition() == null || target.getPosition() == null
                  || asset.getBoardId() != target.getBoardId() || !asset.isEnemyOf(target)
                  || supportSpecialValue(asset, "IF") <= 0 || asset.mpUsed != 0) return null;
            int distance = asset.getPosition().distance(target.getPosition());
            if (distance == 0 || distance > 21) return null;
            if (supportHas(asset, "NoTurret") && !ComputeArc.isInArc(asset.getPosition(), asset.getFacing(),
                  target.getPosition(), Compute.ARC_FORWARD)) return null;
            var game = getGame();
            int best = Integer.MAX_VALUE;
            String bestName = "";
            for (var observer : game.getEntitiesVector()) {
                if (observer.isDestroyed() || observer.getPosition() == null || observer.getBoardId() != target.getBoardId()
                      || asset.isEnemyOf(observer)) continue;
                boolean tagged = game.getTagInfo().stream().anyMatch(tag -> !tag.missed && tag.attackerId == observer.getId()
                      && tag.targetType == Targetable.TYPE_ENTITY && tag.target != null && tag.target.getId() == target.getId());
                if (!tagged && !Objects.equals(indirectSpots.get(observer.getId()), target.getId())) continue;
                var los = supportDirectLos(game, observer, target, null);
                if (!los.canSee() || los.getTargetCover() != LosEffects.COVER_NONE) continue;
                int modifier = los.losModifiers(game).getValue();
                if (observer instanceof BattlefieldSupportAsset spotter) {
                    if (!supportInfantry(spotter) && spotter.getAssetType() != BFSAssetType.EMPLACEMENT
                          && (tagged || !supportHas(spotter, "Spotter"))) modifier += 2;
                } else modifier += Compute.getAttackerMovementModifier(game, observer.getId()).getValue();
                if (modifier < best) {
                    best = modifier;
                    bestName = observer.getShortName();
                }
            }
            if (best == Integer.MAX_VALUE) return null;
            var result = new ToHitData(asset.isVeteranCrew() ? asset.getVeteranSkill() : asset.getSkill(), "Asset skill");
            result.addModifier(1, "indirect fire");
            result.addModifier(-2, "Asset indirect fire");
            result.addModifier(best, "spotter " + bestName);
            if (distance > 14) result.addModifier(4, "long range");
            else if (distance > 7) result.addModifier(2, "medium range");
            appendSupportTargetModifiers(game, asset, target, result);
            return result;
        }

        private record SupportFireOrder(int round, int attacker, int target, int targetNumber, int damage, int groups,
                                        int side, Integer narcTargetNumber, Integer firingLevel) {}

        private synchronized boolean queueSupportFire(int player, int attackerId, int targetId, boolean useNarc, boolean indirect, Integer firingLevel) {
            var game = getGame();
            var turn = game.getTurn();
            if (!game.getPhase().isFiring() || turn == null || turn.playerId() != player
                  || !supportDamage.containsKey(attackerId) || supportFire.containsKey(attackerId)
                  || !(game.getEntity(attackerId) instanceof BattlefieldSupportAsset attacker)
                  || !turn.isValidEntity(attacker, game)) return false;
            var target = game.getEntity(targetId);
            var toHit = indirect ? indirectAssetToHit(attacker, target) : supportFireToHit(game, attacker, target, attacker.getRange(), false, firingLevel);
            var spot = artillerySpot(player, attackerId, game.getRoundCount());
            if (toHit != null && !spot.isEmpty()) toHit.addModifier(1, "artillery spotting");
            var damage = attacker.getDamage();
            if (toHit == null || toHit.cannotSucceed() || toHit.getValue() > 12
                  || !indirect && (damage == null || damage.hits() < 1 || damage.perHit() < 1)) return false;
            var narc = useNarc ? supportNarcToHit(game, attacker, target, firingLevel) : null;
            if (useNarc && (narc == null || narc.cannotSucceed() || narc.getValue() > 12)) return false;
            if (useNarc && !spot.isEmpty()) narc.addModifier(1, "artillery spotting");
            if (useNarc && narc.getValue() > 12) return false;
            if (!spot.isEmpty()) {
                game.getVictoryContext().put(spotKey(player, attackerId, game.getRoundCount()),
                      new ArrayList<>(List.of(spot.get(0), spot.get(1), true)));
            }
            int side = target.getPosition().equals(attacker.getPosition()) ? ToHitData.SIDE_FRONT : target.sideTable(attacker.getPosition());
            if (indirect) game.getVictoryContext().put(ARTILLERY_TMM_PREFIX + attackerId, game.getRoundCount());
            supportFire.put(attackerId, new SupportFireOrder(game.getRoundCount(), attackerId, targetId, toHit.getValue(),
                  indirect ? 5 : damage.perHit(), indirect ? supportSpecialValue(attacker, "IF") : supportFireGroups(attacker, target),
                  side, narc == null ? null : narc.getValue(), firingLevel));
            return true;
        }

        private synchronized void resolveSupportFire() {
            var game = getGame();
            for (var attack : supportFire.values()) {
                if (attack.round() != game.getRoundCount()) continue;
                var attacker = game.getEntity(attack.attacker());
                var target = game.getEntity(attack.target());
                if (attacker == null || target == null) continue;
                if (attack.narcTargetNumber() != null && !target.isDestroyed()) {
                    int roll = Compute.d6(2);
                    boolean hit = roll >= attack.narcTargetNumber();
                    addReport(supportReport(attacker, attacker.getShortName() + " fires NARC at " + target.getShortName()
                          + ". Rolled " + roll + " against " + attack.narcTargetNumber() + (hit ? "; pod attached." : "; missed.")));
                    if (hit) {
                        var location = target.rollHitLocation(ToHitData.HIT_NORMAL, attack.side());
                        if (target instanceof Mek) {
                            while (location.getLocation() != Mek.LOC_CENTER_TORSO
                                  && target.getInternal(location.getLocation()) <= 0) {
                                location = target.getTransferLocation(location);
                            }
                        }
                        target.attachNarcPod(new NarcPod(attacker.getOwner().getTeam(), location.getLocation()));
                    }
                }
                int damage = attack.damage();
                if (target instanceof BattlefieldSupportAsset defender && attack.side() == ToHitData.SIDE_REAR
                      && defender.getAssetType() != BFSAssetType.BATTLE_ARMOR
                      && defender.getAssetType() != BFSAssetType.CONV_INFANTRY
                      && defender.getSpecials().stream().noneMatch(special -> isSpecial(special.code(), "Nimble"))) {
                    damage *= 2;
                }
                for (int group = 1; group <= attack.groups(); group++) {
                    int roll = Compute.d6(2);
                    boolean hit = roll >= attack.targetNumber();
                    addReport(supportReport(attacker, attacker.getShortName() + " fires at " + target.getShortName()
                          + " | Asset group " + group + "/" + attack.groups() + " | needs " + attack.targetNumber()
                          + ", rolls " + roll + " | " + (hit ? damage + " damage" : "miss")));
                    if (hit) {
                        var location = target instanceof BattlefieldSupportAsset ? new HitData(0)
                              : target.rollHitLocation(ToHitData.HIT_NORMAL, attack.side());
                        if (!(target instanceof BattlefieldSupportAsset)) {
                            int cover = supportDirectLos(game, attacker, target, attack.firingLevel()).getTargetCover();
                            if (target.removePartialCoverHits(location.getLocation(), cover, attack.side())) {
                                addReport(supportReport(target, "Partial cover absorbs the Asset's hit."));
                                continue;
                            }
                        }
                        location.setAttackerId(attack.attacker());
                        boolean ai = attacker instanceof BattlefieldSupportAsset asset
                              && asset.getSpecials().stream().anyMatch(special -> isSpecial(special.code(), "AI"))
                              && (target.isConventionalInfantry() || target instanceof BattlefieldSupportAsset defender
                                    && defender.getAssetType() == BFSAssetType.CONV_INFANTRY);
                        if (ai) addReport(damageEntity(target, location, damage, false, DamageType.ANTI_INFANTRY, false, true));
                        else addReport(damageEntity(target, location, damage));
                        creditKill(target, attacker);
                    }
                }
            }
            supportFire.clear();
        }

        @Override
        public Vector<Report> criticalEntity(Entity target, int location, boolean rear, int modifier, boolean rollNumber,
                                              boolean capital, int damage, DamageType type) {
            int bonus = rollNumber && Objects.equals(criticalSeekerTarget.get(), target.getId()) ? 1 : 0;
            return super.criticalEntity(target, location, rear, modifier + bonus, rollNumber, capital, damage, type);
        }

        private String supportDamageKey(int unit) {
            return "ttc.asset.damage." + unit;
        }

        private void storeSupportDamage(int unit, SupportDamage ledger) {
            var saved = getGame().getVictoryContext();
            if (saved == null) return;
            saved.put(supportDamageKey(unit), ledger.checkpoint());
        }

        void registerSupportAsset(BattlefieldSupportAsset asset) {
            if (asset.getAssetType() == BFSAssetType.EMPLACEMENT && !asset.isImmobileAsset()) {
                var specials = new ArrayList<>(asset.getSpecials());
                specials.add(BFSSpecial.of("Immobile"));
                asset.setSpecials(specials);
            }
            if (supportDamage.isEmpty()) {
                setDamageManager(new TWDamageManager() {
                    @Override
                    public Vector<Report> damageEntity(DamageInfo info) {
                        var target = info.entity();
                        var ledger = supportDamage.get(target.getId());
                        if (!(target instanceof BattlefieldSupportAsset) || ledger == null) {
                            Integer previous = criticalSeekerTarget.get();
                            var source = info.hit() == null ? null : getGame().getEntity(info.hit().getAttackerId());
                            if (source instanceof BattlefieldSupportAsset asset && supportHas(asset, "Crit-Seeker")) {
                                criticalSeekerTarget.set(target.getId());
                            } else criticalSeekerTarget.remove();
                            try {
                                return super.damageEntity(info);
                            } finally {
                                if (previous == null) criticalSeekerTarget.remove();
                                else criticalSeekerTarget.set(previous);
                            }
                        }
                        if (target.isDestroyed() || info.damage() <= 0) return new Vector<>();
                        int attacker = info.hit() == null ? Entity.NONE : info.hit().getAttackerId();
                        var type = info.hit() == null ? HitDamageType.DAMAGE_NONE : info.hit().getGeneralDamageType();
                        int applied = supportResistedDamage((BattlefieldSupportAsset) target, info.damage(), type, info.areaSatArty());
                        ledger.apply(getGame().getRoundCount(), applied, attacker, info.damageType() == DamageType.ANTI_INFANTRY);
                        ledger.sameBuildingInfantryHit |= supportInfantry((BattlefieldSupportAsset) target)
                              && sharesInteriorWithInfantry(target, attacker);
                        storeSupportDamage(target.getId(), ledger);
                        var report = supportReport(target, target.getShortName() + " receives " + applied
                              + " Battlefield Support damage" + (applied == info.damage() ? "." : " after armor resistance."));
                        return new Vector<>(List.of(report));
                    }
                });
            }
            supportDamage.computeIfAbsent(asset.getId(), id -> {
                var ledger = new SupportDamage(asset.getAssetType() == BFSAssetType.CONV_INFANTRY);
                var saved = getGame().getVictoryContext();
                if (saved != null) ledger.restore(saved.get(supportDamageKey(id)));
                return ledger;
            });
        }

        private static Report supportReport(Entity target, String text) {
            var report = new Report(1230);
            report.subject = target.getId();
            report.add(text);
            return report;
        }

        void resolveSupportDamage(java.util.function.IntSupplier rollTwoDice) {
            for (var target : getGame().getEntitiesVector()) {
                var ledger = supportDamage.get(target.getId());
                if (!(target instanceof BattlefieldSupportAsset asset) || target.isDestroyed() || ledger == null) continue;
                int check = asset.getDestroyCheck();
                boolean interior = supportInfantry(asset) && assetInterior(asset);
                var building = interior ? getGame().getBoard(asset.getBoardId()).getBuildingAt(asset.getPosition()) : null;
                int effective = building == null ? check : supportProtectedCheck(check,
                      supportBuildingClass(getGame().getHexOf(asset), building.getBuildingType().name()), true, ledger.sameBuildingInfantryHit);
                var result = ledger.resolve(getGame().getRoundCount(), asset.getThreshold(), check, effective, 0, rollTwoDice);
                if (result == null) continue;
                storeSupportDamage(asset.getId(), ledger);
                String roll = result.naturalRoll() == null ? "automatic destruction"
                      : "rolled " + result.naturalRoll() + " + " + result.bonus();
                String outcome = result.destroyed() ? "destroyed" : "Check " + check + " to " + result.remainingCheck();
                addReport(supportReport(asset, asset.getShortName() + ": " + result.damage() + " damage against Threshold "
                      + result.threshold() + ", Check " + result.target() + ", " + roll + "; " + outcome + "."));
                asset.setDestroyCheck(result.remainingCheck());
                if (result.destroyed()) {
                    addReport(destroyEntity(asset, "Battlefield Support Destroy Check"));
                    creditKill(asset, getGame().getEntity(result.lastAttacker()));
                }
            }
        }

        @Override
        protected void prepareForCurrentPhase() {
            clearAssetAmsCounters();
            resolveStructuralHits();
            resolveUrbanIgnition();
            resolveBombingCollapses();
            if (!supportDamage.isEmpty()) releaseDestroyedAssetCarriers();
            updateHostedSmoke(false);
            blockedWallFalls.clear();
            physicalOrigins.clear();
            if (getGame().getPhase().isPhysical()) {
                for (var unit : getGame().getEntitiesVector()) trackPhysicalDisplacement(unit.getId());
            }
            super.prepareForCurrentPhase();
            if (getGame().getPhase().isMovement() && !supportDamage.isEmpty()) {
                assetMovementOrigins.clear();
                fireTravelResolved.clear();
                for (var unit : getGame().getEntitiesVector()) {
                    if (unit instanceof BattlefieldSupportAsset && unit.getPosition() != null) {
                        assetMovementOrigins.put(unit.getId(), unit.getPosition());
                    }
                }
            }
            if (getGame().getPhase().isInitiativeReport() && getGame().getVictoryContext() != null) {
                int round = getGame().getRoundCount();
                getGame().getVictoryContext().keySet().removeIf(key ->
                      key.startsWith(ASSET_TAG_PREFIX) && !key.startsWith(ASSET_TAG_PREFIX + round + ".")
                      || key.startsWith(ARTILLERY_SPOT_PREFIX)
                            && !key.startsWith(ARTILLERY_SPOT_PREFIX + round + ".")
                            && !key.startsWith(ARTILLERY_SPOT_PREFIX + (round - 1) + "."));
            }
            announcePracticeRaid();
            if ((!getGame().getPhase().isMovement() && !getGame().getPhase().isFiring()) || supportDamage.isEmpty()) return;
            var turns = new ArrayList<>(getGame().getTurnsList());
            boolean changed = removeUnavailableAssetTurns(turns, getGame().getPhase().isMovement());
            for (int index = 0; index < turns.size(); index++) {
                var turn = turns.get(index);
                if (!(turn instanceof megamek.common.units.EntityClassTurn classTurn)
                      || classTurn.getTurnCode() >= 0 || turn.isMultiTurn()) continue;
                var selectable = getGame().getEntitiesVector().stream()
                      .filter(unit -> unit.getOwnerId() == turn.playerId() && unit.isSelectableThisTurn()).toList();
                // Native class masks have no BFS bit. Widen an ordinary turn only when
                // every other selectable unit would already pass that mask.
                if (selectable.stream().noneMatch(unit -> supportDamage.containsKey(unit.getId()))
                      || selectable.stream().anyMatch(unit -> !supportDamage.containsKey(unit.getId())
                            && !classTurn.isValidEntity(unit, getGame()))) continue;
                turns.set(index, new GameTurn(turn.playerId()));
                changed = true;
            }
            if (changed) {
                getGame().setTurnVector(turns);
                send(getPacketHelper().createTurnListPacket());
            }
        }

        private boolean removeUnavailableAssetTurns(List<GameTurn> turns, boolean moving) {
            var excluded = new HashMap<Integer, Integer>();
            var unavailable = new HashSet<Integer>();
            for (var unit : getGame().getEntitiesVector()) {
                boolean excludedAsset = unit instanceof BattlefieldSupportAsset asset
                      && (moving ? asset.isImmobileAsset() : asset.isUnloadedThisTurn()
                            || popup(unit) && unit.getPosition() == null);
                if (excludedAsset && unit.isSelectableThisTurn()) {
                    unit.setDone(true);
                    unavailable.add(unit.getId());
                    excluded.merge(unit.getOwnerId(), 1, Integer::sum);
                }
            }
            boolean changed = false;
            for (int i = turns.size() - 1; i >= 0; i--) {
                var turn = turns.get(i);
                if (turn instanceof megamek.common.turns.SpecificEntityTurn exact && unavailable.contains(exact.getEntityNum())) {
                    turns.remove(i);
                    excluded.merge(turn.playerId(), -1, Integer::sum);
                    changed = true;
                }
            }
            for (int i = turns.size() - 1; i >= 0; i--) {
                var turn = turns.get(i);
                if (turn.getClass() == GameTurn.class && excluded.getOrDefault(turn.playerId(), 0) > 0) {
                    turns.remove(i);
                    excluded.merge(turn.playerId(), -1, Integer::sum);
                    changed = true;
                }
            }
            return changed;
        }

        private boolean hostedCopperheadArriving(int round) {
            var saved = getGame().getVictoryContext();
            return hostedArtillery.entrySet().stream().anyMatch(entry -> {
                var owner = entry.getKey();
                return entry.getValue().copperheadGroups() > 0
                      && saved.get(artilleryKey(owner, "launchRound")) instanceof Integer launch
                      && !Boolean.TRUE.equals(saved.get(artilleryKey(owner, "resolved")))
                      && artilleryArrivalRound(launch, saved.get(artilleryKey(owner, "arrivalRound"))) == round;
            });
        }

        @Override
        protected void endCurrentPhase() {
            var game = getGame();
            // MegaMek cannot see hosted strike purchases in its native ammunition inventory.
            if (game.getPhase().isOffboard() && game.getTurnIndex() < 0 && game.hasMoreTurns()
                  && hostedCopperheadArriving(game.getRoundCount())) {
                sendPhaseChange();
                executeCurrentPhase();
                return;
            }
            if (getGame().getPhase().isMovement()) {
                if (awaitVehicleDisplacement()) return;
                for (var unit : getGame().getEntitiesVector()) triggerMineUpdates(unit.getId(), null);
                mineRoutes.clear();
                for (int id : List.copyOf(urbanMoveOrders.keySet())) finishUrbanMove(id);
                urbanMoveOrders.clear();
                finishAssetMovementFire();
                for (var unit : getGame().getEntitiesVector()) detectPopups(unit);
                resolveAssetTransport();
            }
            if (getGame().getPhase().isFiring()) {
                if (!supportDamage.isEmpty()) resolveSupportFire();
                resolveSupportArrows();
                resolveAssetArtillery();
                resolveHostedAerospace();
                resolveStrafing();
                canceledAirAttacks.clear();
                resolvePracticeRaid();
                resolveAir();
                resolveSupportArtillery();
                resolveHostedArtillery();
                resolveMineClearShots();
                indirectSpots.clear();
            }
            if (getGame().getPhase() == GamePhase.END && !supportDamage.isEmpty()) {
                applyAssetHeatAndInteriorFire();
                resolveSupportDamage(() -> Compute.d6(2));
                resolvePopups();
            }
            if (getGame().getPhase() == GamePhase.END) updateHostedSmoke(true);
            if (game.getPhase().isFiring() || game.getPhase().isPhysical()) {
                var actions = game.getActions();
                while (actions.hasMoreElements()) {
                    if (actions.nextElement() instanceof megamek.common.actions.AttackAction attack) noteStructureAttack(attack);
                }
            }
            super.endCurrentPhase();
        }

        @Override
        public List<ServerCommand> getCommandList(Server server) {
            var commands = new ArrayList<>(super.getCommandList(server));
            commands.add(new ServerCommand(server, FORFEIT_COMMAND, "Forfeit a TTC match for your team.") {
                @Override
                public void run(int connId, String[] args) {
                    var players = getGame().getPlayersList().stream().filter(player -> !player.isObserver()).toList();
                    var conceding = getGame().getPlayer(connId);
                    if (conceding == null || conceding.isGhost() || !players.contains(conceding)
                          || !surrenderPhase(getGame().getPhase())) return;
                    if (players.stream().map(Player::getTeam).distinct().count() != 2) return;
                    var winner = players.stream().filter(conceding::isEnemyOf).findFirst().orElse(null);
                    if (winner == null) return;
                    forceVictory(winner, true, true);
                    changePhase(GamePhase.VICTORY);
                }
            });
            return commands;
        }
    }

    private Reply submit(Command command) {
        if (command == null || !gameId.equals(command.gameId()) || command.id() == null
              || !command.id().matches("[0-9a-f-]{36}")) {
            return error(400, "Invalid command or expired game.");
        }
        var prior = receipts.get(command.id());
        if (prior != null) {
            return prior.command().equals(command) ? new Reply(200, prior)
                  : error(409, "This submission ID already identifies another move.");
        }
        if (!isConnected() || snapshot == null || waitingMove != null
              || receipts.values().stream().anyMatch(r -> r.status().equals(QUEUED))) {
            return error(409, "Wait for MegaMek to finish the current move.");
        }
        var unit = snapshot.units().stream().filter(u -> u.id() == command.unit()
              && (u.movable() || u.canPlan() && !command.standStill())).findFirst().orElse(null);
        if (unit == null) {
            return error(409, "This unit cannot move on the current turn.");
        }
        Plot plot;
        try {
            plot = plotMovement(unit, command);
            if (command.torsoOffset() != null && !torsoOffsets(command, plot).contains(command.torsoOffset())) {
                return error(400, "This torso twist is unavailable for the plotted move.");
            }
        } catch (IllegalArgumentException invalid) {
            return error(400, invalid.getMessage());
        }
        var path = plot.path();
        if (command.flight() != null && !flightComplete(path)) return error(400, "Spend the remaining velocity before committing.");
        if (path.getStepVector().isEmpty() && !command.standStill() && plot.roofElevation() == null && plot.carefulDestination() == null && plot.entry() == null) {
            return error(400, "Plot a destination or change facing first.");
        }
        if (!unit.movable()) {
            waitingMove = new Receipt(command, "waiting", revision, plot.facing());
            waitingRound = getGame().getRoundCount();
            waitingOrigin = new Coords(unit.x(), unit.y());
            waitingFacing = unit.facing();
            receipts.put(command.id(), waitingMove);
            return new Reply(202, waitingMove);
        }
        return sendMove(command, plot);
    }

    // MovePath resolves the legs. Preserve the relative choice for the native attack declaration.
    private List<Integer> torsoOffsets(Command command, Plot plot) {
        if (!(plot.path().getEntity() instanceof Mek mek) || command.convertTo() != null
              || command.impactTarget() != null || command.flight() != null || plot.path().getFinalProne()
              || command.maneuver() != null || mek.isAirborne() || !mek.getCrew().isActive()
              || mek.getAlreadyTwisted() || !mek.canChangeSecondaryFacing()
              || !OptionsConstants.RULES_CORE.equals(getGame().getOptions().stringOption(OptionsConstants.RULES_SYSTEM))) {
            return List.of();
        }
        int limit = mek instanceof QuadMek ? 1 : 2;
        return java.util.stream.IntStream.rangeClosed(-limit, limit)
              .filter(offset -> mek.isValidSecondaryFacing(Math.floorMod(mek.getFacing() + offset, 6)))
              .boxed().toList();
    }

    private Reply sendMove(Command command, Plot plot) {
        var path = plot.path();
        if (plot.roofElevation() != null && (supportManager == null
              || !supportManager.queueAssetRoof(getLocalPlayerNumber(), command.unit(), plot.roofElevation()))) {
            return error(409, "The Asset cannot use the roof on this movement turn.");
        }
        if (plot.entry() != null && (supportManager == null
              || !supportManager.queueForcedEntry(getLocalPlayerNumber(), command.unit(), plot.entry()))) {
            return error(409, "The building entry is no longer available.");
        }
        if (plot.carefulDestination() != null && (supportManager == null
              || !supportManager.queueCarefulEntry(getLocalPlayerNumber(), command.unit(), plot.carefulDestination()))) {
            return error(409, "Careful building entry is unavailable.");
        }
        var end = command.flight() == null ? null : path.getFinalCoords();
        var receipt = new Receipt(command, QUEUED, revision, plot.facing(), end == null ? null : new PathHex(end.getX(), end.getY()));
        receipts.put(command.id(), receipt);
        if (command.torsoOffset() == null || command.torsoOffset() == 0) twistOrders.remove(command.unit());
        else twistOrders.put(command.unit(), command.id());
        if (command.mode() == MoveMode.SWIM) {
            path.getEntity().setMovementMode(swimMode(path.getEntity()));
            sendUpdateEntity(path.getEntity());
        }
        var handling = command.handling();
        if (handling != null && handling.action() == MoveStepType.TOW) {
            var trailer = getGame().getEntity(handling.target());
            trailer.setTargetBay(handling.location());
            trailer.setTowedBy(handling.carrier());
            path.getEntity().setTowing(trailer.getId());
            sendUpdateEntity(path.getEntity());
            sendUpdateEntity(trailer);
        }
        moveEntity(command.unit(), path);
        var timer = new javax.swing.Timer(6000, event -> {
            var pending = receipts.get(command.id());
            if (pending.status().equals(QUEUED)) {
                receipts.put(command.id(), new Receipt(command, "unconfirmed", revision, receipt.facing()));
            }
        });
        timer.setRepeats(false);
        timer.start();
        return new Reply(202, receipt);
    }

    private void releaseWaitingMove() {
        if (waitingMove == null || snapshot == null) return;
        var order = waitingMove.command();
        if (!getGame().getPhase().isMovement() || getGame().getRoundCount() != waitingRound) {
            finishWaitingMove("expired");
        } else if (isMyTurn()) {
            var unit = snapshot.units().stream().filter(candidate -> candidate.id() == order.unit() && candidate.movable())
                  .findFirst().orElse(null);
            if (unit == null || !waitingOrigin.equals(new Coords(unit.x(), unit.y())) || unit.facing() != waitingFacing) {
                finishWaitingMove("rejected");
                return;
            }
            try {
                var plot = plotMovement(unit, order);
                if (order.torsoOffset() != null && !torsoOffsets(order, plot).contains(order.torsoOffset())
                      || order.flight() != null && !flightComplete(plot.path()) || !order.standStill()
                      && plot.path().getStepVector().isEmpty() && plot.roofElevation() == null
                      && plot.carefulDestination() == null && plot.entry() == null) {
                    finishWaitingMove("rejected");
                } else if (sendMove(order, plot).status() == 202) {
                    waitingMove = null;
                } else {
                    finishWaitingMove("rejected");
                }
            } catch (IllegalArgumentException invalid) {
                finishWaitingMove("rejected");
            }
        }
    }

    private Receipt finishWaitingMove(String status) {
        var previous = waitingMove;
        waitingMove = null;
        var result = new Receipt(previous.command(), status, revision, previous.facing());
        receipts.put(result.command().id(), result);
        return result;
    }

    private Reply cancelMove(CancelMove cancel) {
        if (cancel == null || !gameId.equals(cancel.gameId())) return error(400, "Invalid cancellation or expired game.");
        if (waitingMove == null || !waitingMove.command().id().equals(cancel.id())) {
            return error(409, "The move is no longer waiting.");
        }
        return new Reply(200, finishWaitingMove("canceled"));
    }

    static boolean supportGroundEntry(EntityMovementMode mode, Hex destination, boolean onRoad, boolean snowSpecial) {
        return supportGroundEntry(mode, destination, onRoad, snowSpecial, false);
    }

    private static boolean supportGroundEntry(EntityMovementMode mode, Hex destination, boolean onRoad,
                                              boolean snowSpecial, boolean onBridge) {
        boolean hover = mode == EntityMovementMode.HOVER;
        boolean wheeled = mode == EntityMovementMode.WHEELED;
        boolean tracked = mode == EntityMovementMode.TRACKED;
        boolean foot = mode == EntityMovementMode.INF_LEG || mode == EntityMovementMode.INF_MOTORIZED;
        if (!tracked && !wheeled && !hover && !foot) return false;
        if (foot && destination.containsTerrain(Terrains.SNOW) && !snowSpecial) return false;
        if (!hover && !onBridge && destination.terrainLevel(Terrains.WATER) > 0 && !destination.containsTerrain(Terrains.ICE)) return false;
        if (onRoad) return true;
        int woods = Math.max(destination.terrainLevel(Terrains.WOODS), destination.terrainLevel(Terrains.JUNGLE));
        if (woods > 0 && (hover || wheeled || tracked && woods > 1)) return false;
        if ((hover || wheeled) && destination.containsTerrain(Terrains.FOLIAGE_ELEV)) return false;
        return !wheeled || !destination.containsAnyTerrainOf(Terrains.ROUGH, Terrains.RUBBLE);
    }

    static int supportElevationCost(int previousLevel, int nextLevel, boolean reverse, boolean onRoad) {
        int levels = Math.abs(nextLevel - previousLevel);
        if (reverse && levels > 0) throw new IllegalArgumentException("An Asset cannot change levels during a Reverse move.");
        if (levels > (onRoad ? 2 : 1)) throw new IllegalArgumentException("The Asset cannot climb or descend that many levels in one hex.");
        return levels * 2;
    }

    static int supportConditionCost(EntityMovementMode mode, Hex hex, boolean snowSpecial, boolean sandSpecial) {
        boolean tracked = mode == EntityMovementMode.TRACKED;
        boolean wheeled = mode == EntityMovementMode.WHEELED;
        boolean mudApplies = mode != EntityMovementMode.HOVER && mode != EntityMovementMode.INF_JUMP
              && mode != EntityMovementMode.VTOL;
        int cost = mudApplies && hex.containsTerrain(Terrains.MUD) ? 1 : 0;
        if (wheeled && !snowSpecial && hex.containsTerrain(Terrains.ICE)) cost++;
        if (wheeled && !sandSpecial && hex.containsTerrain(Terrains.SAND)) cost++;
        if ((tracked || wheeled) && hex.containsTerrain(Terrains.SNOW)) cost++;
        return cost;
    }

    private int supportRouteCost(BattlefieldSupportAsset asset, MovePath path, boolean reverse) {
        var board = getBoard();
        var mode = asset.getMovementMode();
        var previous = asset.getPosition();
        int previousLevel = board.getHex(previous).getLevel() + asset.getElevation();
        int used = 0;
        boolean snow = asset.getSpecials().stream().anyMatch(special -> special.code().equalsIgnoreCase("Snow"));
        boolean sand = asset.getSpecials().stream().anyMatch(special -> special.code().equalsIgnoreCase("Sand"));
        for (var step : path.getStepVector()) {
            var position = step.getPosition();
            if (mode == EntityMovementMode.VTOL) {
                var hex = board.getHex(position);
                if (step.getElevation() < supportVtolClearance(hex)) {
                    throw new IllegalArgumentException("The VTOL must clear terrain at " + position.getBoardNum() + ".");
                }
                int level = hex.getLevel() + step.getElevation();
                used += Math.abs(level - previousLevel);
                if (!previous.equals(position)) used += 1 + supportConditionCost(mode, hex, snow, sand);
                else if (level == previousLevel) used += step.getMp();
                previous = position;
                previousLevel = level;
                continue;
            }
            if (previous.equals(position)) {
                if (!nimbleSupport(asset) || step.getType() != MoveStepType.TURN_LEFT && step.getType() != MoveStepType.TURN_RIGHT) {
                    used += step.getMp();
                }
                continue;
            }
            var hex = board.getHex(position);
            var fromHex = board.getHex(previous);
            boolean wasOnRoof = fromHex.containsTerrain(Terrains.BUILDING)
                  && previousLevel == fromHex.getLevel() + fromHex.terrainLevel(Terrains.BLDG_ELEV);
            boolean onRoof = hex.containsTerrain(Terrains.BUILDING) && step.getElevation() == hex.terrainLevel(Terrains.BLDG_ELEV);
            if (supportInfantry(asset) && (wasOnRoof || onRoof)) {
                int delta = hex.getLevel() + step.getElevation() - previousLevel;
                if (wasOnRoof != onRoof || delta != 0 && (!supportHas(asset, "Zipline") || delta < -2 || delta > 1)) {
                    throw new IllegalArgumentException("Ground infantry must stay on roofs of equal level unless equipped with Zipline.");
                }
                used++;
                previous = position;
                previousLevel = hex.getLevel() + step.getElevation();
                continue;
            }
            boolean building = hex.containsTerrain(Terrains.BUILDING) && step.getElevation() < hex.terrainLevel(Terrains.BLDG_ELEV);
            boolean garage = building && urbanMarker(hex, "garage");
            boolean motorized = mode == EntityMovementMode.INF_MOTORIZED;
            if (building && urbanMarker(hex, "castle-brian")) {
                throw new IllegalArgumentException("Entering Castle Brian requires scenario permission.");
            }
            if (building && motorized && !garage && position.allAdjacent().stream().allMatch(neighbor ->
                  board.contains(neighbor) && board.getHex(neighbor).containsTerrain(Terrains.BUILDING))) {
                throw new IllegalArgumentException("Motorized infantry need an exterior approach to that building hex.");
            }
            if (building && !supportInfantry(asset) && !garage) {
                throw new IllegalArgumentException("Only a garage provides ground vehicle access to this building.");
            }
            if (asset.getAssetType() == BFSAssetType.CONV_INFANTRY && hex.containsTerrain(Terrains.FIRE)
                  && !supportHas(asset, "FireResistant") && !Compute.isInBuilding(getGame(), step.getElevation(), position, board.getBoardId())) {
                throw new IllegalArgumentException("Conventional infantry must jump over burning ground.");
            }
            boolean pavement = step.isPavementStep();
            boolean bridge = hex.containsTerrain(Terrains.BRIDGE) && step.getElevation() == hex.terrainLevel(Terrains.BRIDGE_ELEV);
            if (!supportGroundEntry(mode, hex, pavement, snow, bridge)) {
                throw new IllegalArgumentException("The Asset cannot enter terrain at " + position.getBoardNum() + ".");
            }
            int level = hex.getLevel() + step.getElevation();
            int levelCost = supportElevationCost(previousLevel, level, reverse, pavement);
            if (building && supportInfantry(asset) && !motorized && !garage) {
                used += 1 + levelCost;
                previous = position;
                previousLevel = level;
                continue;
            }
            used += 1 + levelCost + (garage ? 1 : 0) + supportConditionCost(mode, hex, snow, sand);
            if (!pavement && mode != EntityMovementMode.HOVER) {
                for (int terrain : hex.getTerrainTypes()) {
                    if (terrain != Terrains.MUD && terrain != Terrains.ICE && terrain != Terrains.SAND && terrain != Terrains.SNOW) {
                        used += hex.getTerrain(terrain).movementCost(asset);
                    }
                }
            }
            previous = position;
            previousLevel = level;
        }
        return used;
    }

    static int reverseSupportMp(int mp) {
        return Math.ceilDiv(mp, 2);
    }

    private static boolean infantryTransport(Entity carrier) {
        return (carrier instanceof Tank || carrier instanceof Mek)
              && carrier.getTransports().stream().anyMatch(bay -> bay instanceof InfantryTransporter
                    || bay instanceof BattleArmorHandles);
    }

    private static Integer roofAccess(Entity unit, Board board) {
        if (!(unit instanceof BattlefieldSupportAsset asset) || !supportInfantry(asset)
              || asset.getMovementMode() == EntityMovementMode.INF_MOTORIZED || unit.getPosition() == null) return null;
        var hex = board.getHex(unit.getPosition());
        int roof = hex.terrainLevel(Terrains.BLDG_ELEV);
        if (roof <= 0 || urbanMarker(hex, "castle-brian")) return null;
        return unit.getElevation() == roof ? 0 : assetInterior(asset) ? roof : null;
    }

    private static boolean canAdjustAltitude(Entity entity) {
        return entity.getMovementMode() == EntityMovementMode.VTOL
              || entity.getMovementMode() == EntityMovementMode.WIGE;
    }

    private static boolean canLoadInfantry(Entity carrier, Entity passenger) {
        if (!(passenger instanceof Infantry) || passenger.isEnemyOf(carrier)
              || passenger.isDestroyed() || !passenger.isDeployed() || passenger.getBoardId() != carrier.getBoardId()
              || passenger.getPosition() == null || !passenger.isLoadableThisTurn()
              || CraneRules.mustBoardByCrane(carrier, passenger)) return false;
        int reach = carrier.getRunMP();
        if (!Compute.getLoadableCoords(carrier, carrier.getPosition(), carrier.getBoardId()).contains(carrier.getPosition())) reach++;
        return carrier.getPosition().distance(passenger.getPosition()) <= reach
              && carrier.canLoad(passenger, false, passenger.getElevation());
    }

    private static Passenger passengerView(Entity unit) {
        var hex = unit.getPosition();
        return new Passenger(unit.getId(), unit.getShortName(), hex == null ? null : new PathHex(hex.getX(), hex.getY()));
    }

    private TransportStatus transportStatus(Entity carrier, boolean canAct) {
        if (!infantryTransport(carrier)) return null;
        var aboard = carrier.getLoadedUnits().stream().filter(Infantry.class::isInstance)
              .map(LiveGateway::passengerView).toList();
        boolean available = canAct && getGame().getPhase().isMovement();
        var load = available ? getEntitiesVector().stream().filter(unit -> canLoadInfantry(carrier, unit))
              .map(LiveGateway::passengerView).toList() : List.<Passenger>of();
        var unload = available ? carrier.getUnloadableUnits().stream().filter(Infantry.class::isInstance)
              .map(LiveGateway::passengerView).toList() : List.<Passenger>of();
        // External handles and clamps alone don't warrant an empty infantry panel.
        if (aboard.isEmpty() && load.isEmpty() && unload.isEmpty()
              && carrier.getTransports().stream().noneMatch(InfantryTransporter.class::isInstance)) return null;
        return new TransportStatus(aboard, load, unload);
    }

    private List<UnloadSite> unloadSites(MovePath path, Entity passenger) {
        var carrier = path.getEntity();
        var destination = path.getFinalCoords();
        int boardId = path.getFinalBoardId();
        var hex = getGame().getHex(destination, boardId);
        int elevation = path.getFinalElevation();
        if (AirborneDismountRules.isCarrierAirborne(carrier, hex, elevation)) {
            if (!AirborneDismountRules.canDismountFromAirborneCarrier(getGame(), carrier, passenger)) {
                throw new IllegalArgumentException("This infantry must be unloaded after landing.");
            }
            return sameHexUnload(passenger, destination, boardId,
                  AirborneDismountRules.dismountElevation(passenger, hex, elevation));
        }
        var loadable = Compute.getLoadableCoords(carrier, destination, boardId);
        var towed = new HashSet<>(carrier.getAllTowedUnits());
        var tractor = getGame().getEntity(carrier.getTowedBy());
        if (tractor == null && loadable.contains(destination) && towed.isEmpty()) {
            return sameHexUnload(passenger, destination, boardId, elevation);
        }
        if (tractor != null) {
            towed.add(tractor.getId());
            towed.addAll(tractor.getAllTowedUnits());
        }
        var occupied = new HashSet<Coords>();
        for (int id : towed) {
            var unit = getGame().getEntity(id);
            if (unit != null && unit.getBoardId() == boardId) occupied.add(unit.getPosition());
        }
        var allowed = Compute.getAcceptableUnloadPositions(destination.allAdjacent(), boardId, passenger,
              getGame(), hex.getLevel() + elevation);
        return allowed.stream().filter(coords -> !occupied.contains(coords))
              .map(coords -> new UnloadSite(destination.direction(coords), new PathHex(coords.getX(), coords.getY())))
              .toList();
    }

    private List<UnloadSite> sameHexUnload(Entity passenger, Coords target, int boardId, int level) {
        var hex = getGame().getHex(target, boardId);
        if (passenger.isLocationProhibited(target, boardId, level) || !passenger.isElevationValid(level, hex)
              || Compute.stackingViolation(getGame(), passenger, level, target, boardId, null,
                    passenger.climbMode(), false) != null) return List.of();
        return List.of(new UnloadSite(null, new PathHex(target.getX(), target.getY())));
    }

    private static boolean carefulBuildingEntry(megamek.common.game.Game game, Mek mek, Coords target) {
        var origin = mek.getPosition();
        var board = game.getBoard(mek.getBoardId());
        if (origin == null || !board.contains(target) || origin.distance(target) != 1
              || origin.direction(target) != mek.getFacing() || mek.isProne() || mek.isImmobile() || mek.getElevation() != 0) return false;
        var from = board.getHex(origin);
        var into = board.getHex(target);
        if (!into.containsTerrain(Terrains.BUILDING) || from.containsTerrain(Terrains.BUILDING)
              || urbanMarker(into, "castle-brian") || urbanMarker(into, "civilian")
              || mek.isLocationProhibited(target, board.getBoardId(), 0)) return false;
        int rise = Math.abs(into.getLevel() - from.getLevel());
        return rise <= mek.getMaxElevationChange() && mek.getRunMP() >= 2 + rise
              && Compute.stackingViolation(game, mek, 0, target, board.getBoardId(), null, mek.climbMode(), false) == null;
    }

    static boolean canForceEntry(megamek.common.game.Game game, Mek mek, Coords from, Coords to) {
        var board = game.getBoard(mek.getBoardId());
        var building = board.getBuildingAt(to);
        if (building == null || from.distance(to) != 1 || mek.isImmobile()) return false;
        var hex = board.getHex(to);
        var type = ManagedGame.supportBuildingClass(hex, building.getBuildingType().name());
        return hex.containsTerrain(Terrains.BUILDING) && type != SupportBuildingClass.CASTLE_BRIAN
              && (type == SupportBuildingClass.CIVILIAN || mek.getWeightClass() + (mek.hasActiveTSM() ? 1 : 0)
                    >= EntityWeightClass.WEIGHT_LIGHT + type.ordinal() - SupportBuildingClass.LIGHT.ordinal())
              && Math.abs(board.getHex(from).getLevel() - hex.getLevel()) <= mek.getMaxElevationChange()
              && !mek.isLocationProhibited(to, board.getBoardId(), 0)
              && Compute.stackingViolation(game, mek, 0, to, board.getBoardId(), null, false, false) == null
              && footprintEndpoint(game, board, mek, to, mek.getFacing(), 0);
    }

    // Leave the approach to the native handler. Its TW wall collision would charge a
    // class-dependent cost and apply a second, unrelated damage roll on this step.
    static ForcedEntry splitEntry(MovePath path, Mek mek, Coords dest, boolean deliberate) {
        var game = mek.getGame();
        var board = game.getBoard(mek.getBoardId());
        var hex = board.getHex(dest);
        if (path.length() == 0 || !hex.containsTerrain(Terrains.BUILDING) || path.isJumping()) return null;
        int facing = path.getFinalFacing();
        int turns = 0;
        while (path.length() > 0 && (path.getLastStep().getType() == MoveStepType.TURN_LEFT
              || path.getLastStep().getType() == MoveStepType.TURN_RIGHT)) {
            path.removeLastStep();
            turns++;
        }
        if (path.length() == 0) return null;
        var step = path.getLastStep();
        boolean shift = switch (step.getType()) {
            case LATERAL_LEFT, LATERAL_RIGHT, LATERAL_LEFT_BACKWARDS, LATERAL_RIGHT_BACKWARDS -> true;
            default -> false;
        };
        if (!shift && step.getType() != MoveStepType.FORWARDS && step.getType() != MoveStepType.BACKWARDS) return null;
        boolean reverse = step.isThisStepBackwards();
        // Core substitutes its wall-entry cost for the last step, so retain the native side-step surcharge.
        int shiftCost = shift && !mek.isUsingManAce() ? 1 : 0;
        path.removeLastStep();
        var from = path.getFinalCoords();
        var origin = board.getHex(from);
        if (path.getFinalElevation() != 0 || origin.containsTerrain(Terrains.BUILDING)
              && board.getBuildingAt(from) == board.getBuildingAt(dest)) return null;
        int rise = hex.getLevel() - origin.getLevel();
        if (path.getFinalProne() || !canForceEntry(game, mek, from, dest) || reverse && rise != 0
              || path.length() > 0 && !path.isMoveLegal()) {
            throw new IllegalArgumentException("This BattleMech cannot force entry at " + dest.getBoardNum() + ".");
        }
        return new ForcedEntry(from, dest, path.getFinalFacing(), facing,
              path.getMpUsed() + 2 + Math.abs(rise) + shiftCost + turns, deliberate);
    }

    private void validateUrbanMekRoute(MovePath path, Mek mek, MoveMode mode) {
        if (supportManager == null || totalWarfareRules()) return;
        var board = getGame().getBoard(mek.getBoardId());
        var origin = mek.getPosition();
        var previous = board.getHex(origin);
        int elevation = mek.getElevation();
        for (var step : path.getStepVector()) {
            var position = step.getPosition();
            if (position.equals(origin)) {
                elevation = step.getElevation();
                continue;
            }
            var hex = board.getHex(position);
            int nextElevation = step.getElevation();
            if (!path.isJumping() || step == path.getLastStep()) {
                boolean inside = hex.containsTerrain(Terrains.BUILDING) && nextElevation < hex.terrainLevel(Terrains.BLDG_ELEV);
                if (inside && urbanMarker(hex, "castle-brian")) {
                    throw new IllegalArgumentException("A BattleMech cannot force entry into Castle Brian.");
                }
                if (!path.isJumping()) {
                    boolean fromRoof = previous.containsTerrain(Terrains.BUILDING)
                          && elevation == previous.terrainLevel(Terrains.BLDG_ELEV);
                    boolean ontoRoof = hex.containsTerrain(Terrains.BUILDING)
                          && nextElevation == hex.terrainLevel(Terrains.BLDG_ELEV);
                    int delta = hex.getLevel() + nextElevation - previous.getLevel() - elevation;
                    if (fromRoof != ontoRoof || fromRoof && (delta > 0 || delta < -1
                          || delta != 0 && (mode == MoveMode.REVERSE || step.isThisStepBackwards()) || urbanMarker(hex, "civilian") && !urbanMarker(previous, "civilian"))) {
                        throw new IllegalArgumentException("Use a legal roof-to-roof move or jump to change levels.");
                    }
                }
                if (inside && !urbanMarker(hex, "civilian")) {
                    var building = board.getBuildingAt(position);
                    if (building != null) {
                        int minimum = switch (building.getBuildingType().name()) {
                            case "MEDIUM" -> EntityWeightClass.WEIGHT_MEDIUM;
                            case "HEAVY" -> EntityWeightClass.WEIGHT_HEAVY;
                            case "HARDENED", "WALL" -> EntityWeightClass.WEIGHT_ASSAULT;
                            default -> EntityWeightClass.WEIGHT_LIGHT;
                        };
                        boolean wasInside = previous.containsTerrain(Terrains.BUILDING)
                              && elevation < previous.terrainLevel(Terrains.BLDG_ELEV);
                        if (!wasInside && (path.isJumping() || mek.getWeightClass() + (mek.hasActiveTSM() ? 1 : 0) < minimum)) {
                            throw new IllegalArgumentException("This BattleMech cannot force entry at " + position.getBoardNum() + ".");
                        }
                    }
                }
            }
            origin = position;
            previous = hex;
            elevation = nextElevation;
        }
    }

    private List<MoveStepType> maneuvers(Command command, Plot plot) {
        var path = plot.path();
        var entity = path.getEntity();
        if (command.flight() != null || command.convertTo() != null || command.impactTarget() != null || command.mode() == null || command.unjam() || command.standStill() || command.transport() != null
              || plot.entry() != null || plot.carefulDestination() != null || plot.roofElevation() != null
              || entity instanceof BattlefieldSupportAsset) return List.of();
        var options = getGame().getOptions();
        var result = new ArrayList<MoveStepType>();
        boolean still = path.getStepVector().isEmpty();
        var endpoint = path.getFinalCoords();
        var hex = getBoard().getHex(endpoint);
        if (still && entity instanceof Mek mek && mek.canAbandon()) result.add(MoveStepType.ABANDON);
        if (entity.isManualShutdown()) {
            if (still && !entity.isShutDownThisPhase()) result.add(MoveStepType.STARTUP);
            return result;
        }
        if (!entity.isActive()) return result;
        if (megamek.common.units.BulldozerRules.clearRubbleIllegalReason(entity, hex, getGame()) == null) {
            result.add(MoveStepType.CLEAR_RUBBLE);
        }
        if (still && entity.canEjectCrew()) {
            if (entity instanceof Mek mek && !mek.hasTorsoMountedCockpit() && !mek.hasQuirk(OptionsConstants.QUIRK_NEG_NO_EJECT)) {
                result.add(MoveStepType.EJECT);
            } else if (entity instanceof Tank) {
                var crew = new ConvInfantry();
                crew.setGame(getGame());
                for (int i = -1; i < 6; i++) {
                    var hexPos = i < 0 ? endpoint : endpoint.translated(i);
                    if (getBoard().contains(hexPos) && !crew.isLocationProhibited(hexPos)) {
                        result.add(MoveStepType.EJECT);
                        break;
                    }
                }
            }
        }
        if (entity.canFlee(endpoint) && (still || path.getMpUsed() < path.getMaxMP())) result.add(MoveStepType.FLEE);
        if (entity instanceof Mek || entity instanceof Tank) {
            // Core omits immobile units from initiative and movement, leaving no turn to restart.
            if (totalWarfareRules() && !entity.isStartupThisPhase()) result.add(MoveStepType.SHUTDOWN);
            if (!path.isJumping() && options.booleanOption(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_EVADE)
                  && path.getLastStepMovementType() != EntityMovementType.MOVE_SPRINT) result.add(MoveStepType.EVADE);
            if (!path.getFinalHullDown() && !path.isJumping() && options.booleanOption(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_HULL_DOWN)
                  && (entity instanceof Tank tank ? hex.containsTerrain(Terrains.FORTIFIED) && !tank.isLargeVehicleForHullDown()
                        : entity.canGoHullDown())) result.add(MoveStepType.HULL_DOWN);
            if (entity instanceof Tank && entity.getSwarmAttackerId() != Entity.NONE) result.add(MoveStepType.SHAKE_OFF_SWARMERS);
        }
        if (entity.hasSearchlight() && getGame().getPlanetaryConditions().getLight().isDuskOrFullMoonOrMoonlessOrPitchBack()) {
            result.add(MoveStepType.SEARCHLIGHT);
        }
        if (entity.hasWorkingMisc(MiscType.F_CHAFF_POD)) result.add(MoveStepType.CHAFF);
        if (options.booleanOption(OptionsConstants.ADVANCED_GROUND_MOVEMENT_VEHICLE_ADVANCED_MANEUVERS)
              && (entity instanceof Tank || entity instanceof QuadVee)
              && (entity.getMovementMode() == EntityMovementMode.WHEELED || entity.getMovementMode() == EntityMovementMode.HOVER
                    || entity.getMovementMode() == EntityMovementMode.VTOL)
              && path.getLastStep() != null && path.getLastStep().getNStraight() >= 3)
            result.add(MoveStepType.BOOTLEGGER);
        if (!entity.isAirborne() && hex.containsTerrain(Terrains.INDUSTRIAL_ELEVATOR)) {
            var lift = getGame().getIndustrialElevator(BoardLocation.of(endpoint, path.getFinalBoardId()));
            int level = path.getFinalElevation();
            if (lift != null && lift.isFunctional() && lift.isPlatformAt(level)
                  && lift.getCurrentLoad(getGame()) <= lift.getCapacityTons()) {
                if (level < lift.getShaftTop()) result.add(MoveStepType.ELEVATOR_ASCEND);
                if (level > lift.getShaftBottom()) result.add(MoveStepType.ELEVATOR_DESCEND);
            }
        }
        if (still && entity.hasWorkingMisc(MiscType.F_TRENCH_CAPABLE) && MoveStep.isFortifiableTerrain(hex)) result.add(MoveStepType.FORTIFY);
        if (entity instanceof Infantry infantry) {
            if (still && options.booleanOption(OptionsConstants.ADVANCED_TAC_OPS_DIG_IN) && getGame().isOnGroundMap(entity)
                  && entity.getAltitude() == 0 && entity.getElevation() == 0) {
                if (!infantry.isMechanized() && (infantry.getDugIn() == Infantry.DUG_IN_NONE || infantry.canDigInFromDeck())
                      && MoveStep.isFortifiableTerrain(hex)) result.add(MoveStepType.DIG_IN);
                if (!infantry.isHitTheDeck() && infantry.getDugIn() == Infantry.DUG_IN_NONE) result.add(MoveStepType.HIT_THE_DECK);
            }
            if (options.booleanOption(OptionsConstants.ADVANCED_TAC_OPS_TAKE_COVER)
                  && Infantry.hasValidCover(getGame(), endpoint, path.getFinalElevation())) result.add(MoveStepType.TAKE_COVER);
        }
        return result;
    }

    private ToHitData impactRoll(Command command, MovePath path) {
        var target = getGame().getEntity(command.impactTarget());
        return command.mode() == MoveMode.JUMP ? DfaAttackAction.toHit(getGame(), command.unit(), target, path)
              : new ChargeAttackAction(command.unit(), target.getTargetType(), target.getId(), target.getPosition()).toHit(getGame(), path);
    }

    private Plot plotImpact(Command command) {
        var entity = getGame().getEntity(command.unit());
        var defender = getGame().getEntity(command.impactTarget());
        var destination = new Coords(command.x(), command.y());
        boolean jump = command.mode() == MoveMode.JUMP;
        if (defender == null || !canDisplay(defender) || !entity.isEnemyOf(defender)
              || !destination.equals(defender.getPosition()) || entity.getBoardId() != defender.getBoardId()
              || entity instanceof BattlefieldSupportAsset || entity.isAirborneVTOLorWIGE()
              || (jump ? !entity.canDFA() : !entity.canCharge())
              || !jump && command.mode() != MoveMode.AUTO && command.mode() != MoveMode.RUN && command.mode() != MoveMode.WALK
              || command.maneuver() != null || command.unjam() || command.standStill() || command.carefulEntry()
              || command.failEntry() || command.posture() != null || command.facing() != null || command.transport() != null
              || command.elevation() != null || command.route() == null || command.route().isEmpty()) {
            throw new IllegalArgumentException("Trace a route ending on a visible opponent for a charge or DFA.");
        }
        var path = new MovePath(getGame(), entity);
        traceMovement(path, entity.getPosition(), destination, command.route(), command.mode());
        path.removeLastStep();
        path.addStep(jump ? MoveStepType.DFA : MoveStepType.CHARGE);
        int budget = jump ? entity.getJumpMP() : command.mode() == MoveMode.WALK ? entity.getWalkMP() : entity.getRunMP();
        if (path.length() < 2 || !destination.equals(path.getFinalCoords()) || path.getMpUsed() > budget) {
            throw new IllegalArgumentException("The route cannot reach the target within this movement allowance.");
        }
        var roll = impactRoll(command, path);
        if (roll == null || roll.cannotSucceed() || roll.getValue() > 12 || !path.isMoveLegal()) {
            throw new IllegalArgumentException(roll == null ? "No legal attack on this route." : roll.getDesc());
        }
        path.getLastStep().setTarget(defender);
        return new Plot(path, budget, path.getMpUsed());
    }

    private int sprintBudget(Entity unit) {
        if (!getGame().getOptions().booleanOption(OptionalRule.SPRINT.option) || unit.getSprintMP() <= unit.getRunMP()) return 0;
        var step = new MoveStep(new MovePath(getGame(), unit), MoveStepType.FORWARDS);
        return step.canUseSprint(getGame()) ? unit.getSprintMP() : 0;
    }

    private boolean carefulStand(Entity unit) {
        return unit instanceof Mek && (unit.isProne() || unit.isHullDown()) && unit.getWalkMP() > 2
              && getGame().getOptions().booleanOption(OptionalRule.CAREFUL_STAND.option);
    }

    private Boolean climbMode(Entity unit) {
        if (unit instanceof BattlefieldSupportAsset || unit.isAirborne()) return null;
        return switch (unit.getMovementMode()) {
            case HYDROFOIL, NAVAL, SUBMARINE, INF_UMU, VTOL, BIPED_SWIM, QUAD_SWIM -> null;
            default -> new MovePath(getGame(), unit).getFinalClimbMode();
        };
    }

    private record Flight(int altitude, int velocity, int remaining, int fuel, boolean airborne, boolean spheroid, boolean space,
                          List<MoveStepType> choices, List<AirManeuver> maneuvers, List<BayOrder> bays) {}
    private record BayOrder(String code, String name) {}
    private record AirManeuver(int id, String name, boolean facing) {}

    private static boolean flightEnded(MovePath path) {
        return path.contains(MoveStepType.RECOVER) || path.contains(MoveStepType.JOIN) || path.contains(MoveStepType.UNDOCK)
              || path.contains(MoveStepType.LAND) || path.contains(MoveStepType.VERTICAL_LAND)
              || path.contains(MoveStepType.TAKEOFF) || path.contains(MoveStepType.VERTICAL_TAKE_OFF)
              || path.contains(MoveStepType.OFF) || path.contains(MoveStepType.RETURN) || path.contains(MoveStepType.EJECT);
    }

    private boolean flightComplete(MovePath path) {
        return flightEnded(path) || path.isMoveLegal() || path.getEntity() instanceof IAero aero
              && !getBoard().isSpace() && aero.isSpheroid() && path.getLastStep() != null && path.getLastStep().isLegal(path);
    }

    private List<MoveStepType> flightChoices(Entity unit, IAero aero, MovePath path) {
        if (flightEnded(path) || path.contains(MoveStepType.LAUNCH)) return List.of();
        var options = new ArrayList<MoveStepType>();
        var pos = path.getFinalCoords();
        var board = getBoard();
        boolean start = path.getLastStep() == null;
        if (board.isSpace()) {
            if (start || path.getLastStep().getType() == MoveStepType.ACC) options.add(MoveStepType.ACC);
            if (path.getFinalVelocity() > 0 && (start || path.getLastStep().getType() == MoveStepType.DEC)) options.add(MoveStepType.DEC);
            if (path.getFinalVelocityLeft() > 0 && !board.contains(pos.translated(path.getFinalFacing()))) options.add(MoveStepType.OFF);
        } else if (!unit.isAirborne()) {
            if (start && aero.canTakeOffHorizontally() && aero.hasRoomForHorizontalTakeOff() == null) options.add(MoveStepType.TAKEOFF);
            if (start && aero.canTakeOffVertically()) options.add(MoveStepType.VERTICAL_TAKE_OFF);
        } else {
            if (path.getFinalAltitude() < 10) options.add(MoveStepType.UP);
            if (path.getFinalAltitude() > 1) options.add(MoveStepType.DOWN);
            if (path.getFinalAltitude() - board.getHex(pos).ceiling(true) == 1) {
                if (aero.canLandHorizontally() && aero.hasRoomForHorizontalLanding(unit.getBoardId(), pos) == null) options.add(MoveStepType.LAND);
                if (aero.canLandVertically() && aero.hasRoomForVerticalLanding(unit.getBoardId(), pos) == null) options.add(MoveStepType.VERTICAL_LAND);
            }
            if (aero.isSpheroid()) options.add(MoveStepType.HOVER);
            else {
                if (start || path.getLastStep().getType() == MoveStepType.ACC) options.add(MoveStepType.ACC);
                if (path.getFinalVelocity() > 0 && (start || path.getLastStep().getType() == MoveStepType.DEC)) options.add(MoveStepType.DEC);
                options.add(MoveStepType.ACCELERATION);
                options.add(MoveStepType.DECELERATION);
            }
            if (unit.canEjectCrew()) options.add(MoveStepType.EJECT);
            boolean border = pos.getX() == 0 || pos.getY() == 0 || pos.getX() == board.getWidth()-1 || pos.getY() == board.getHeight()-1;
            if (aero.isSpheroid() ? border && unit.getWalkMP() > 0 :
                  path.getFinalVelocityLeft() > 0 && !board.contains(pos.translated(path.getFinalFacing()))) {
                options.add(MoveStepType.OFF);
                if (getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_AERO_RULES_RETURN_FLYOVER)) options.add(MoveStepType.RETURN);
            }
        }
        if (board.contains(pos.translated(path.getFinalFacing()))) options.add(MoveStepType.FORWARDS);
        options.add(MoveStepType.TURN_LEFT);
        options.add(MoveStepType.TURN_RIGHT);
        return options;
    }

    private List<AirManeuver> airManeuvers(Entity unit, IAero aero, MovePath path) {
        if (getBoard().isSpace() || !unit.isAirborne() || aero.isSpheroid() || aero.didFailManeuver() || flightEnded(path) || path.contains(MoveStepType.LAUNCH)
              || path.contains(MoveStepType.MANEUVER)) return List.of();
        var results = new ArrayList<AirManeuver>();
        int distance = path.getLastStep() == null ? 0 : path.getLastStep().getDistance();
        int ceiling = getBoard().isGround() ? 0 : getBoard().getHex(path.getFinalCoords()).ceiling(true);
        for (int i = 1; i < ManeuverType.MAN_SIZE; i++) {
            if (ManeuverType.canPerform(i, path.getFinalVelocityLeft(), path.getFinalAltitude(), ceiling,
                  aero.isVSTOL(), distance, getBoard(), path)) {
                results.add(new AirManeuver(i, ManeuverType.getTypeName(i),
                      i == ManeuverType.MAN_IMMELMAN || i == ManeuverType.MAN_SPLIT_S));
            }
        }
        return results;
    }

    private void airManeuver(Entity unit, IAero aero, MovePath path, String order) {
        var parts = order.split("/", -1);
        if (parts.length != 3) throw new IllegalArgumentException("Invalid maneuver.");
        int id = Integer.parseInt(parts[1]);
        int facing = Integer.parseInt(parts[2]);
        if (facing < 0 || facing > 5 || airManeuvers(unit, aero, path).stream().noneMatch(m -> m.id() == id)) {
            throw new IllegalArgumentException("That maneuver is unavailable.");
        }
        int velocity = path.getFinalVelocityLeft();
        path.addManeuver(id);
        var steps = new ArrayList<MoveStepType>();
        switch (id) {
            case ManeuverType.MAN_HAMMERHEAD -> steps.add(MoveStepType.YAW);
            case ManeuverType.MAN_HALF_ROLL -> steps.add(MoveStepType.ROLL);
            case ManeuverType.MAN_BARREL_ROLL -> steps.add(MoveStepType.DEC);
            case ManeuverType.MAN_IMMELMAN -> steps.addAll(List.of(MoveStepType.UP, MoveStepType.UP, MoveStepType.DEC, MoveStepType.DEC));
            case ManeuverType.MAN_SPLIT_S -> steps.addAll(List.of(MoveStepType.DOWN, MoveStepType.DOWN, MoveStepType.ACC));
            case ManeuverType.MAN_LOOP -> steps.add(MoveStepType.LOOP);
            case ManeuverType.MAN_VIFF -> steps.addAll(Collections.nCopies(Math.max(0, velocity), MoveStepType.DEC));
            case ManeuverType.MAN_SIDE_SLIP_LEFT, ManeuverType.MAN_SIDE_SLIP_RIGHT -> {
                var direction = id == ManeuverType.MAN_SIDE_SLIP_LEFT ? MoveStepType.LATERAL_LEFT : MoveStepType.LATERAL_RIGHT;
                steps.addAll(Collections.nCopies(getBoard().isGround() ? 8 : 1, direction));
                if (getBoard().isGround()) steps.addAll(Collections.nCopies(8, MoveStepType.FORWARDS));
            }
            default -> throw new IllegalArgumentException("Unknown flight maneuver.");
        }
        for (var step : steps) {
            path.addStep(step, true, true, id);
            if (!getBoard().contains(path.getFinalCoords()) || path.getLastStep().getMovementType(false) == EntityMovementType.MOVE_ILLEGAL) {
                throw new IllegalArgumentException("This maneuver cannot be completed here.");
            }
        }
        if (id == ManeuverType.MAN_IMMELMAN || id == ManeuverType.MAN_SPLIT_S) path.rotatePathfinder(facing, true, id);
        if (id == ManeuverType.MAN_VIFF) path.addStep(MoveStepType.UP);
    }

    private List<BayOrder> flightBays(Entity unit, MovePath path) {
        if ((!unit.isAirborne() && !getBoard().isSpace()) || !flightComplete(path) || flightEnded(path) || path.contains(MoveStepType.LAUNCH)) return List.of();
        var options = new ArrayList<BayOrder>();
        var bays = unit.getFighterBays();
        for (int i = 0; i < bays.size(); i++) {
            var bay = bays.get(i);
            for (var craft : bay.getLaunchableUnits()) {
                options.add(new BayOrder("LAUNCH/" + i + "/" + craft.getId(), "Launch " + craft.getShortName()
                      + " #" + craft.getId() + " / bay " + (i+1)));
            }
        }
        var collars = unit.getDockingCollars();
        if (getBoard().isSpace()) for (int i = 0; i < collars.size(); i++) {
            for (var craft : collars.get(i).getLaunchableUnits()) {
                options.add(new BayOrder("UNDOCK/" + i + "/" + craft.getId(), "Undock " + craft.getShortName()
                      + " #" + craft.getId() + " / collar " + (i + 1)));
            }
        }
        for (var carrier : getGame().getEntitiesVector(path.getFinalCoords())) {
            if (carrier == unit || !(carrier instanceof IAero other) || !carrier.isAero() || !carrier.isDone()
                  || !canDisplay(carrier) || carrier.isEnemyOf(unit)
                  || carrier.getFacing() != path.getFinalFacing() || carrier.getAltitude() != path.getFinalAltitude()
                  || other.getCurrentVelocity() != path.getFinalVelocity() || !carrier.canLoad(unit)) continue;
            String target = carrier.getShortName() + " #" + carrier.getId();
            if (carrier.isCapitalFighter()) {
                if (unit.isCapitalFighter() && unit.getOwnerId() == carrier.getOwnerId()
                      && getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER))
                    options.add(new BayOrder("JOIN/" + carrier.getId(), "Join " + target));
            } else if (unit instanceof megamek.common.units.Dropship) {
                options.add(new BayOrder("DOCK/" + carrier.getId(), "Dock with " + target));
            } else options.add(new BayOrder("RECOVER/" + carrier.getId(), "Recover on " + target));
        }
        return options;
    }

    private Flight flight(Entity unit, MovePath route) {
        if (!(unit instanceof IAero aero) || !unit.isAero()) return null;
        var path = route == null ? new MovePath(getGame(), unit) : route;
        return new Flight(path.getFinalAltitude(), path.getFinalVelocity(), path.getFinalVelocityLeft(),
              aero.getCurrentFuel(), unit.isAirborne(), aero.isSpheroid(), getBoard().isSpace(), flightChoices(unit, aero, path), airManeuvers(unit, aero, path), flightBays(unit, path));
    }

    private Plot plotFlight(Entity unit, Command command) {
        var path = new MovePath(getGame(), unit);
        if (!(unit instanceof IAero aero) || !unit.isAero() || command.flight() == null || command.flight().size() > 512
              || command.mode() != null || command.handling() != null || command.posture() != null || command.maneuver() != null
              || command.transport() != null || command.unjam() || command.impactTarget() != null || command.convertTo() != null
              || command.carefulEntry() || command.failEntry() || command.climb() != null || command.elevation() != null
              || command.standStill() && !command.flight().isEmpty()) throw new IllegalArgumentException("Use flight controls for this unit.");
        for (var instruction : command.flight()) {
            if (instruction == null) throw new IllegalArgumentException("Missing flight step.");
            if (instruction.startsWith("LAUNCH/") || instruction.startsWith("RECOVER/") || instruction.startsWith("UNDOCK/")
                  || instruction.startsWith("JOIN/") || instruction.startsWith("DOCK/")) {
                var valid = flightBays(unit, path).stream().map(BayOrder::code).collect(java.util.stream.Collectors.toSet());
                var launches = new TreeMap<Integer, Vector<Integer>>();
                var undock = new TreeMap<Integer, Vector<Integer>>();
                for (String choice : instruction.split(",", -1)) {
                    if (!valid.remove(choice)) throw new IllegalArgumentException("That flight bay order is unavailable.");
                    var parts = choice.split("/");
                    if (parts[0].equals("LAUNCH")) {
                        launches.computeIfAbsent(Integer.parseInt(parts[1]), k -> new Vector<>()).add(Integer.parseInt(parts[2]));
                    } else if (parts[0].equals("UNDOCK")) {
                        undock.computeIfAbsent(Integer.parseInt(parts[1]), k -> new Vector<>()).add(Integer.parseInt(parts[2]));
                    } else if (choice.equals(instruction)) {
                        path.addStep(parts[0].equals("JOIN") ? MoveStepType.JOIN : MoveStepType.RECOVER, Integer.parseInt(parts[1]), -1);
                        if (parts[0].equals("DOCK")) path.getLastStep().setDocking(true);
                    } else throw new IllegalArgumentException("Recovery requires a separate order.");
                }
                if (!undock.isEmpty()) path.addStep(MoveStepType.UNDOCK, undock);
                if (!launches.isEmpty()) path.addStep(MoveStepType.LAUNCH, launches);
                if (path.getLastStep() == null || path.getLastStep().getMovementType(false) == EntityMovementType.MOVE_ILLEGAL) {
                    throw new IllegalArgumentException("Cannot use the bay during this step.");
                }
                continue;
            }
            if (instruction.startsWith("MAN/")) {
                airManeuver(unit, aero, path, instruction);
                continue;
            }
            var step = MoveStepType.valueOf(instruction);
            if (!flightChoices(unit, aero, path).contains(step)) throw new IllegalArgumentException("That flight step is unavailable.");
            path.addStep(step);
            if (path.getLastStep() == null || step != path.getLastStep().getType()
                  || path.getLastStep().getMovementType(false) == EntityMovementType.MOVE_ILLEGAL
                  || !getBoard().contains(path.getFinalCoords())) throw new IllegalArgumentException("MegaMek rejected this flight step.");
        }
        return new Plot(path, unit.getRunMP(), path.getMpUsed());
    }

    private static int swimBudget(Entity entity) {
        return entity instanceof Mek && !entity.isImmobile() && entity.isUnderwater() ? entity.getActiveUMUCount() : 0;
    }

    private static EntityMovementMode swimMode(Entity entity) {
        return entity instanceof QuadMek ? EntityMovementMode.QUAD_SWIM : EntityMovementMode.BIPED_SWIM;
    }

    private List<Handling> handling(Command order, Plot plot) {
        var path = plot.path();
        var actor = path.getEntity();
        if (actor instanceof BattlefieldSupportAsset || !actor.isActive() || order.mode() == null || order.standStill()
              || order.maneuver() != null || order.transport() != null || order.convertTo() != null || order.impactTarget() != null
              || order.unjam() || plot.entry() != null || plot.carefulDestination() != null || plot.roofElevation() != null
              || path.getFinalProne()) return List.of();
        var options = new ArrayList<Handling>();
        var end = path.getFinalCoords();
        var game = getGame();
        if (path.isValidPositionForBrace(end, path.getFinalBoardId(), path.getFinalFacing())
              && path.getMpUsed() + actor.getBraceMPCost() <= plot.budget()) {
            for (int location : actor.getValidBraceLocations())
                options.add(new Handling(MoveStepType.BRACE, Entity.NONE, location, Entity.NONE,
                      "Brace / " + actor.getLocationName(location)));
        }
        if (actor instanceof Infantry && path.getStepVector().isEmpty() && game.containsMinefield(end)) {
            var fields = game.getMinefields(end);
            for (int i = 0; i < fields.size(); i++) {
                var field = fields.get(i);
                options.add(new Handling(MoveStepType.CLEAR_MINEFIELD, i, field.getType(), field.getDensity(),
                      "Attempt clearance / " + megamek.common.equipment.Minefield.getDisplayableName(field.getType())
                      + " #" + (i + 1) + " at " + end.getBoardNum()));
            }
        }
        if (actor.canLayMine() && (!actor.isBattleArmor() || path.getLastStep() == null || path.isJumping()
              || path.getLastStepMovementType() == EntityMovementType.MOVE_VTOL_WALK)) {
            for (var mount : actor.getMisc()) {
                if (mount.canFire() && (mount.getType().hasFlag(MiscType.F_MINE)
                      || mount.getType().hasFlag(MiscType.F_VEHICLE_MINE_DISPENSER))) {
                    options.add(new Handling(MoveStepType.LAY_MINE, actor.getEquipmentNum(mount), mount.getMineType(),
                          0, "Lay " + mount.getDesc() + " / " + mountLocation(actor, mount) + " at " + end.getBoardNum()));
                }
            }
        }
        if (actor.isTractor() && path.getStepVector().isEmpty()) {
            var chain = new ArrayList<Integer>(actor.getAllTowedUnits());
            chain.add(actor.getId());
            for (var pos : actor.getHitchLocations()) for (var other : game.getEntitiesVector(pos)) {
                if (other.getOwnerId() != actor.getOwnerId() || !actor.canTow(other.getId())) continue;
                for (int id : chain) {
                    var link = game.getEntity(id);
                    if (link == null) continue;
                    int slot = 0;
                    for (var hitch : link.getTransports()) {
                        if (hitch.canTow(other)) options.add(new Handling(MoveStepType.TOW, other.getId(), slot, id,
                              "Tow " + other.getShortName() + " #" + other.getId() + " via #" + id + " hitch " + (slot + 1)));
                        slot++;
                    }
                }
            }
        }
        for (int id : actor.getAllTowedUnits()) {
            var trailer = game.getEntity(id);
            if (trailer != null && trailer.isElevationValid(path.getFinalElevation(), getBoard().getHex(end))) {
                options.add(new Handling(MoveStepType.DISCONNECT, id, 0, 0, "Disconnect " + trailer.getShortName() + " #" + id));
            }
        }
        var objects = new ArrayList<>(game.getGroundObjects(end));
        objects.addAll(game.getEntitiesVector(end).stream().filter(Entity::isCarryableObject).toList());
        for (int i = 0; i < objects.size(); i++) {
            var item = objects.get(i);
            if (item instanceof Entity e && !canDisplay(e) || !actor.canPickupCarryableObject(item)) continue;
            var locations = actor.getPickupLocationMap(item);
            if (locations.isEmpty()) locations = Map.of("Default", Entity.LOC_NONE);
            for (var loc : locations.entrySet()) options.add(new Handling(MoveStepType.PICKUP_CARGO, i, loc.getValue(),
                  item.getId(), "Pick up " + item + " / " + loc.getKey()));
        }
        for (var loc : actor.getDropCargoLocationMap().entrySet()) {
            options.add(new Handling(MoveStepType.DROP_CARGO, 0, loc.getValue(), 0, "Drop cargo / " + loc.getKey()));
        }
        return options;
    }

    private Plot plotMovement(Unit unit, Command command) {
        if (command.flight() != null || unit.movement() != null && unit.movement().flight() != null && command.convertTo() == null) {
            return plotFlight(getGame().getEntity(unit.id()), command);
        }
        if (command.mode() != MoveMode.SWIM) return plotGroundMovement(unit, command);
        var actor = getGame().getEntity(unit.id());
        if (swimBudget(actor) == 0 || command.convertTo() != null || command.climb() != null || command.posture() != null
              || command.impactTarget() != null || command.transport() != null || command.unjam() || command.carefulEntry()) {
            throw new IllegalArgumentException("Swimming requires an underwater unit with working UMUs.");
        }
        var prior = actor.getMovementMode();
        try {
            actor.setMovementMode(swimMode(actor));
            return plotGroundMovement(unit, command);
        } finally {
            actor.setMovementMode(prior);
        }
    }

    private Plot plotGroundMovement(Unit unit, Command command) {
        var actor = getGame().getEntity(unit.id());
        if (command.mode() == MoveMode.SPRINT && (sprintBudget(actor) == 0 || command.unjam())) {
            throw new IllegalArgumentException("Sprinting is unavailable for this move.");
        }
        if (command.climb() != null && (climbMode(actor) == null || command.mode() == null || command.mode() == MoveMode.JUMP
              || command.impactTarget() != null || command.carefulEntry() || command.convertTo() != null)) {
            throw new IllegalArgumentException("Climb mode requires a ground route.");
        }
        if (command.posture() != Posture.CAREFUL_STAND) return plotConfiguration(unit, command);
        if (!carefulStand(actor) || command.impactTarget() != null) throw new IllegalArgumentException("Careful stand unavailable.");
        boolean prior = actor.isCarefulStand();
        try {
            actor.setCarefulStand(true);
            return plotConfiguration(unit, command);
        } finally {
            actor.setCarefulStand(prior);
        }
    }

    private Plot plotConfiguration(Unit unit, Command command) {
        if (command.convertTo() == null) return plotWithAction(unit, command);
        var entity = getGame().getEntity(unit.id());
        var allowed = conversion(entity, true);
        if (allowed == null || allowed.forms().stream().noneMatch(form -> form.id() == command.convertTo())
              || command.standStill() || command.impactTarget() != null || command.maneuver() != null || command.unjam()
              || command.carefulEntry() || command.failEntry() || command.transport() != null || command.posture() != null
              || command.elevation() != null || command.mode() == null || command.mode() == MoveMode.JUMP) {
            throw new IllegalArgumentException("This conversion is unavailable for the selected movement.");
        }
        boolean previous = entity.isConvertingNow();
        try {
            entity.setConvertingNow(true);
            return plotWithAction(unit, command);
        } finally {
            entity.setConvertingNow(previous);
        }
    }

    private Plot plotWithAction(Unit unit, Command command) {
        if (command.handling() != null && command.impactTarget() != null) throw new IllegalArgumentException("Choose one movement action.");
        if (command.impactTarget() != null) return plotImpact(command);
        var plot = plotRoute(unit, command);
        var choice = command.handling();
        if (choice != null) {
            if (!handling(command, plot).contains(choice)) throw new IllegalArgumentException("That movement action is unavailable.");
            var path = plot.path();
            var actor = path.getEntity();
            int previous = actor.getTowing();
            try {
                switch (choice.action()) {
                    case TOW -> { actor.setTowing(choice.target()); path.addStep(MoveStepType.TOW); }
                    case DISCONNECT -> path.addStep(choice.action(), getGame().getEntity(choice.target()));
                    case PICKUP_CARGO -> path.addStep(choice.action(), Map.of(MoveStep.CARGO_PICKUP_KEY,
                          choice.target(), MoveStep.CARGO_LOCATION_KEY, choice.location()));
                    case DROP_CARGO, BRACE -> path.addStep(choice.action(), choice.location());
                    case CLEAR_MINEFIELD -> path.addStep(choice.action(), getGame().getMinefields(path.getFinalCoords()).get(choice.target()));
                    case LAY_MINE -> {
                        if (path.getLastStep() == null && actor.isBattleArmor() && actor.getMovementMode() == EntityMovementMode.INF_JUMP)
                            path.addStep(MoveStepType.START_JUMP);
                        path.addStep(choice.action(), choice.target());
                    }
                    default -> throw new IllegalArgumentException("Unknown movement action.");
                }
                if (!path.isMoveLegal() || path.getMpUsed() > plot.budget() || path.getLastStep() == null
                      || path.getLastStep().getType() != choice.action()) throw new IllegalArgumentException("Illegal movement action.");
                return new Plot(path, plot.budget(), path.getMpUsed());
            } finally {
                if (choice.action() == MoveStepType.TOW) actor.setTowing(previous);
            }
        }
        if (command.maneuver() == null) return plot;
        if (!maneuvers(command, plot).contains(command.maneuver())) {
            throw new IllegalArgumentException("This action is not available for the current route.");
        }
        var path = plot.path();
        path.addStep(command.maneuver());
        if (!path.isMoveLegal() || path.getLastStep() == null || path.getLastStep().getType() != command.maneuver()
              || path.getMpUsed() > plot.budget() && command.maneuver() != MoveStepType.FLEE) {
            throw new IllegalArgumentException("MegaMek cannot perform this action on the selected route.");
        }
        return new Plot(path, Math.max(plot.budget(), path.getMpUsed()), path.getMpUsed());
    }

    private Plot plotRoute(Unit unit, Command command) {
        var entity = getGame().getEntity(unit.id());
        var target = new Coords(command.x(), command.y());
        var origin = entity.getPosition();
        if (command.unjam() && (!entity.canUnjamRAC() || command.standStill() || command.carefulEntry()
              || command.failEntry() || command.transport() != null || command.elevation() != null
              || command.mode() == null || command.mode() == MoveMode.JUMP || command.mode() == MoveMode.RUN)) {
            throw new IllegalArgumentException("Choose a walking route or stay in place to clear a jam.");
        }
        if (command.standStill()) {
            if (!target.equals(origin) || command.mode() != null || command.facing() != null
                  || command.posture() != null || command.elevation() != null || command.transport() != null || command.carefulEntry() || command.failEntry() || (command.route() != null && !command.route().isEmpty())) {
                throw new IllegalArgumentException("Standing still keeps the unit in its current hex and facing.");
            }
            return new Plot(new MovePath(getGame(), entity), 0, 0);
        }
        if (!getBoard().contains(target)) {
            throw new IllegalArgumentException("Choose a hex on the board.");
        }
        if (command.facing() != null && (command.facing() < 0 || command.facing() > 5)) {
            throw new IllegalArgumentException("Choose a valid facing.");
        }

        var path = new MovePath(getGame(), entity);
        var mode = command.mode();
        if (command.climb() != null && command.climb() != path.getFinalClimbMode()) {
            path.addStep(command.climb() ? MoveStepType.CLIMB_MODE_ON : MoveStepType.CLIMB_MODE_OFF);
        }
        if (command.convertTo() != null) {
            path.addStep(MoveStepType.CONVERT_MODE);
            if (entity instanceof LandAirMek lam && lam.getConversionModeFor(path.getFinalConversionMode()) != command.convertTo()) {
                path.addStep(MoveStepType.CONVERT_MODE);
            }
            var finalMode = path.getFinalConversionMode();
            int converted = entity instanceof LandAirMek lam ? lam.getConversionModeFor(finalMode)
                  : finalMode.isTrackedOrWheeled() ? QuadVee.CONV_MODE_VEHICLE : QuadVee.CONV_MODE_MEK;
            if (converted != command.convertTo()) throw new IllegalArgumentException("MegaMek could not reach this configuration.");
        }
        if (mode == MoveMode.LATERAL && (!(entity instanceof QuadMek) || !path.canShift())) {
            throw new IllegalArgumentException("Only a quad in a shift-capable configuration can move laterally.");
        }
        if (command.carefulEntry()) {
            if (command.failEntry() || supportManager == null || totalWarfareRules() || !(entity instanceof Mek mek)
                  || command.transport() != null || command.facing() != null || command.posture() != null
                  || command.elevation() != null || !carefulBuildingEntry(getGame(), mek, target)) {
                throw new IllegalArgumentException("Careful entry requires a standing BattleMech facing an adjacent building and a full running move.");
            }
            int budget = entity.getRunMP();
            return new Plot(path, budget, budget, List.of(), null, new PathHex(target.getX(), target.getY()));
        }
        var transport = command.transport();
        Entity passenger = null;
        if (transport != null) {
            var options = transportStatus(entity, true);
            if (options == null || transport.action() == null || mode == null || mode == MoveMode.JUMP) {
                throw new IllegalArgumentException("Infantry transport orders require a ground move by an eligible carrier.");
            }
            var eligible = transport.action() == TransportAction.LOAD ? options.load() : options.unload();
            if (eligible.stream().noneMatch(candidate -> candidate.id() == transport.passenger())) {
                throw new IllegalArgumentException("That infantry unit is no longer available for this transport order.");
            }
            passenger = getGame().getEntity(transport.passenger());
        }
        var support = entity instanceof BattlefieldSupportAsset asset ? asset : null;
        if (support != null && (support.isJumpMode() ? mode != MoveMode.JUMP
              : mode != MoveMode.WALK && (mode != MoveMode.REVERSE || nimbleSupport(support)))) {
            throw new IllegalArgumentException("Use the movement mode printed on the Asset card.");
        }
        boolean vtol = supportVtol(entity);
        boolean altitudeControls = canAdjustAltitude(entity);
        Integer elevation = command.elevation();
        Integer roof = roofAccess(entity, getBoard());
        if (elevation != null && roof != null && elevation.equals(roof) && target.equals(origin)
              && mode == MoveMode.WALK && transport == null && command.facing() == null
              && command.posture() == null && (command.route() == null || command.route().isEmpty())) {
            if (Compute.stackingViolation(getGame(), entity, elevation, origin, entity.getBoardId(),
                  null, entity.climbMode(), false) != null) throw new IllegalArgumentException("The destination level is full.");
            int mp = ((BattlefieldSupportAsset) entity).getMp();
            return new Plot(path, mp, mp, List.of(), elevation, null);
        }
        if (vtol && mode != MoveMode.WALK || elevation != null && (!altitudeControls || mode == MoveMode.JUMP)) {
            throw new IllegalArgumentException("Use the VTOL movement controls to set clearance.");
        }
        if (elevation != null && (elevation < (vtol ? supportVtolClearance(getBoard().getHex(target)) : 0) || elevation > 50)) {
            throw new IllegalArgumentException("The final VTOL elevation must clear the destination terrain.");
        }
        if (altitudeControls && !target.equals(origin)) {
            var departure = getBoard().getHex(origin);
            if (!vtol && !AirborneDismountRules.isCarrierAirborne(entity, departure, entity.getElevation())) {
                path.addStep(MoveStepType.UP);
                if (elevation == null) elevation = entity.getElevation();
            }
            if (elevation != null) {
                int climb = getBoard().getHex(target).getLevel() + elevation
                      - departure.getLevel() - path.getFinalElevation();
                if (climb > entity.getRunMP()) throw new IllegalArgumentException("The unit cannot climb that far this turn.");
                for (int i = 0; i < climb; i++) path.addStep(MoveStepType.UP);
            }
        }
        var posture = command.posture();
        if (posture != null && (!(entity instanceof Mek) || mode == null || mode == MoveMode.JUMP
              || (entity.isProne() || entity.isHullDown()) != (posture != Posture.GO_PRONE))) {
            throw new IllegalArgumentException("Choose a ground movement mode and a posture action valid for this BattleMech.");
        }
        if (posture == Posture.CAREFUL_STAND) {
            path.addStep(MoveStepType.CAREFUL_STAND);
        } else if (posture == Posture.GET_UP) {
            path.addStep(MoveStepType.GET_UP);
        }
        int budget = mode == MoveMode.WALK || mode == MoveMode.REVERSE ? entity.getWalkMP()
              : mode == MoveMode.JUMP ? entity.getJumpMP() : mode == MoveMode.SPRINT ? sprintBudget(entity)
              : mode == MoveMode.SWIM ? entity.getActiveUMUCount() : entity.getRunMP();
        if (support != null && mode == MoveMode.REVERSE) budget = reverseSupportMp(support.getMp());
        boolean infantryGroundMove = mode != MoveMode.JUMP && entity instanceof Infantry;
        if (budget <= 0 && !infantryGroundMove && support == null && origin.equals(target)
              && command.facing() == null && command.posture() == null && command.transport() == null
              && command.elevation() == null && !command.unjam() && (command.route() == null || command.route().isEmpty())
              && (mode == MoveMode.AUTO || mode == MoveMode.WALK)) return new Plot(path, 0, 0);
        if (budget <= 0 && !infantryGroundMove) {
            throw new IllegalArgumentException("This unit has no movement points for that mode.");
        }
        if (mode == null) {
            if (origin.distance(target) != 1) {
                throw new IllegalArgumentException("Choose a neighboring hex for a quick move.");
            }
            turnTo(path, origin.direction(target));
            path.addStep(MoveStepType.FORWARDS);
        } else if (command.route() != null && !command.route().isEmpty()) {
            traceMovement(path, origin, target, command.route(), mode);
        } else if (mode == MoveMode.LATERAL && !origin.equals(target)) {
            traceMovement(path, origin, target, List.of(new PathHex(target.getX(), target.getY())), mode);
        } else if (!origin.equals(target)) {
            if (origin.distance(target) > budget && !(infantryGroundMove && origin.distance(target) == 1)) {
                throw new IllegalArgumentException("The destination is beyond this mode's movement points.");
            }
            if (mode == MoveMode.JUMP) {
                path.addStep(MoveStepType.START_JUMP);
            }
            if (command.route() != null) {
                throw new IllegalArgumentException("Trace each hex of the route before committing.");
            }
            path.findPathTo(target, mode == MoveMode.SWIM ? MoveStepType.SWIM : mode == MoveMode.REVERSE ? MoveStepType.BACKWARDS : MoveStepType.FORWARDS);
        } else if (mode == MoveMode.JUMP && command.facing() != null && command.facing() != unit.facing()) {
            throw new IllegalArgumentException("Choose a landing hex to jump, or use Walk to turn in place.");
        }
        if (altitudeControls && elevation != null) {
            int current = path.getFinalElevation();
            var step = current < elevation ? MoveStepType.UP : MoveStepType.DOWN;
            for (int i = 0; i < Math.abs(current - elevation); i++) path.addStep(step);
        }
        if (mode == MoveMode.LATERAL && !entity.hasQuirk(OptionsConstants.QUIRK_POS_POWER_REVERSE)
              && path.getStepVector().stream().anyMatch(step -> step.isThisStepBackwards())) {
            budget = entity.getWalkMP();
        }
        if (command.facing() != null) {
            turnTo(path, command.facing());
        }
        if (posture == Posture.GO_PRONE) {
            path.addStep(MoveStepType.GO_PRONE);
        }
        if (transport != null && transport.action() == TransportAction.LOAD) {
            if (!Compute.getLoadableCoords(entity, target, path.getFinalBoardId()).contains(passenger.getPosition())
                  || !entity.canLoad(passenger, true, path.getFinalElevation())) {
                throw new IllegalArgumentException("Finish within loading reach and at the passenger's elevation.");
            }
            path.addStep(MoveStepType.LOAD, passenger, passenger.getPosition());
        }
        List<UnloadSite> unloadSites = List.of();
        if (transport != null && transport.action() == TransportAction.UNLOAD) {
            unloadSites = unloadSites(path, passenger);
            if (unloadSites.isEmpty()) throw new IllegalArgumentException("No legal dismount hex at this destination.");
            var selected = transport.direction() == null ? unloadSites.getFirst() : unloadSites.stream()
                  .filter(site -> Objects.equals(site.direction(), transport.direction())).findFirst().orElse(null);
            if (selected == null) {
                if (command.id() != null) throw new IllegalArgumentException("Choose a legal dismount hex.");
                selected = unloadSites.getFirst();
            }
            if (selected.direction() == null) path.addStep(MoveStepType.UNLOAD, passenger);
            else path.addStep(MoveStepType.UNLOAD, passenger, new Coords(selected.hex().x(), selected.hex().y()));
        }
        if (!target.equals(path.getFinalCoords())) {
            throw new IllegalArgumentException("MegaMek could not reach the destination hex.");
        }
        if (supportManager != null && !totalWarfareRules() && entity instanceof Mek mek && transport == null
              && getBoard().getHex(target).containsTerrain(Terrains.BUILDING) && !path.isJumping()) {
            var approach = path.clone();
            var entry = splitEntry(approach, mek, target, command.failEntry());
            if (entry != null) {
                if (command.unjam()) throw new IllegalArgumentException("Cannot clear a jam during forced entry.");
                validateUrbanMekRoute(approach, mek, mode);
                if (entry.deliberate() && urbanMarker(getBoard().getHex(target), "civilian")) {
                    throw new IllegalArgumentException("Civilian entry destroys the building automatically.");
                }
                if (entry.cost() > budget) throw new IllegalArgumentException("Entry requires " + entry.cost() + " MP.");
                if ((mode == MoveMode.AUTO || mode == MoveMode.LATERAL) && entry.cost() <= mek.getWalkMP()) budget = mek.getWalkMP();
                return new Plot(approach, budget, entry.cost(), List.of(), null, null, entry);
            }
        }
        if (command.failEntry()) throw new IllegalArgumentException("Deliberate failure requires a forced building entry.");
        if (support != null && !target.equals(origin) && !supportHas(support, "FireResistant")) {
            var hex = getBoard().getHex(target);
            if (hex.containsTerrain(Terrains.FIRE) && path.getFinalElevation() <= hex.terrainLevel(Terrains.BLDG_ELEV)
                  && !(supportInfantry(support) && Compute.isInBuilding(getGame(), path.getFinalElevation(), target, getBoard().getBoardId()))) {
                throw new IllegalArgumentException("The Asset cannot voluntarily end its move in a burning hex.");
            }
        }
        if (support != null && support.isJumpMode()
              && !supportGroundEntry(EntityMovementMode.INF_LEG, getBoard().getHex(target), false, false)) {
            throw new IllegalArgumentException("Choose a legal ground landing hex for the infantry Asset.");
        }
        if (command.unjam()) {
            int allowance = entity.getWalkMP() + (path.getLastStep() != null && path.getLastStep().isOnlyPavementOrRoad() ? 1 : 0);
            if (path.getMpUsed() > allowance || (entity instanceof Tank && path.getMpUsed() > 0
                  && getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_TAC_OPS_TANK_CREWS)
                  && entity.getCrew().getSize() < 2)) {
                throw new IllegalArgumentException("This route does not allow jam recovery.");
            }
            path.addStep(MoveStepType.UNJAM_RAC);
        }
        int used = support == null || support.isJumpMode() ? path.getMpUsed()
              : supportRouteCost(support, path, mode == MoveMode.REVERSE);
        if (support != null && mode == MoveMode.WALK && !path.getStepVector().isEmpty()
              && path.getLastStep().isOnlyPavementOrRoad()
              && (support.getMovementMode() == EntityMovementMode.TRACKED
                    || support.getMovementMode() == EntityMovementMode.WHEELED
                    || support.getMovementMode() == EntityMovementMode.HOVER)) budget++;
        if (infantryGroundMove && origin.distance(target) == 1
              && path.getLastStepMovementType() == EntityMovementType.MOVE_WALK) {
            // MegaMek can classify a first step as walking even when it exceeds the printed infantry MP.
            budget = Math.max(entity.getWalkMP(), used);
        } else if ((mode == MoveMode.AUTO || mode == MoveMode.LATERAL) && used <= entity.getWalkMP()) {
            budget = entity.getWalkMP();
        }
        if (used > budget) {
            String budgetName = mode == MoveMode.AUTO ? "Run" : "The selected movement mode";
            throw new IllegalArgumentException("This route costs " + used + " MP including turns. "
                  + budgetName + " allows " + budget + " MP.");
        }
        if (!path.isMoveLegal()) {
            throw new IllegalArgumentException("MegaMek ruled a step in this route illegal.");
        }
        if (entity instanceof Mek mek) validateUrbanMekRoute(path, mek, mode);
        if (!footprintEndpoint(getGame(), getBoard(), entity, path.getFinalCoords(), path.getFinalFacing(), path.getFinalElevation())) {
            throw new IllegalArgumentException("The final hex and facing leave an occupied or illegal trailer footprint.");
        }
        return new Plot(path, budget, used, unloadSites, null, null);
    }

    private void traceMovement(MovePath path, Coords origin, Coords target, List<PathHex> route, MoveMode mode) {
        if (mode == MoveMode.JUMP) {
            path.addStep(MoveStepType.START_JUMP);
        }
        var previous = origin;
        for (var hex : route) {
            if (hex == null) {
                throw new IllegalArgumentException("The route contains an invalid hex.");
            }
            var next = new Coords(hex.x(), hex.y());
            if (!getBoard().contains(next) || previous.distance(next) != 1) {
                throw new IllegalArgumentException("Trace the route through neighboring hexes.");
            }
            if (mode == MoveMode.LATERAL) {
                // MegaMek maps both rear diagonals, whose step names describe the turn before backing up.
                path.addStep(MoveStepType.stepTypeForRelativeDirection(previous.direction(next), path.getFinalFacing()));
                if (!next.equals(path.getFinalCoords())) {
                    throw new IllegalArgumentException("MegaMek could not shift into that hex.");
                }
            } else {
                boolean reverse = mode == MoveMode.REVERSE;
                turnTo(path, (previous.direction(next) + (reverse ? 3 : 0)) % 6);
                path.addStep(mode == MoveMode.SWIM ? MoveStepType.SWIM : reverse ? MoveStepType.BACKWARDS : MoveStepType.FORWARDS);
            }
            previous = next;
        }
        if (!previous.equals(target)) {
            throw new IllegalArgumentException("The final hex must match the traced route.");
        }
    }

    private static void turnTo(MovePath path, int facing) {
        int turns = Math.floorMod(facing - path.getFinalFacing(), 6);
        for (int step = 0; step < Math.min(turns, 6 - turns); step++) {
            path.addStep(turns <= 3 ? MoveStepType.TURN_RIGHT : MoveStepType.TURN_LEFT);
        }
    }

    private Reply previewMovement(Command command) {
        if (command == null || !gameId.equals(command.gameId()) || command.mode() == null && command.flight() == null) {
            return error(400, "Choose a movement mode for the current game.");
        }
        if (!isConnected() || snapshot == null) {
            return error(409, "Waiting for the MegaMek player connection.");
        }
        var unit = snapshot.units().stream().filter(candidate -> candidate.id() == command.unit()
              && (candidate.movable() || candidate.canPlan())).findFirst().orElse(null);
        if (unit == null) {
            return error(409, "This unit cannot move on the current turn.");
        }
        try {
            var plot = plotMovement(unit, command);
            var path = plot.path();
            List<PathHex> route = new ArrayList<>();
            var previous = path.getEntity().getPosition();
            for (var step : path.getStepVector()) {
                var next = step.getPosition();
                if (next != null && !next.equals(previous)) {
                    route.add(new PathHex(next.getX(), next.getY()));
                    previous = next;
                }
            }
            if (plot.entry() != null) route.add(new PathHex(plot.entry().destination().getX(), plot.entry().destination().getY()));
            if (plot.carefulDestination() != null) route.add(plot.carefulDestination());
            return new Reply(200, new MovePreview(plot.used(), plot.budget() - plot.used(),
                  plot.facing(), plot.movement(), command.flight() != null ? flightComplete(path) : plot.entry() != null || !path.getStepVector().isEmpty()
                        || plot.roofElevation() != null || plot.carefulDestination() != null, route, plot.unloadSites(), plot.entry() != null
                        && !urbanMarker(getBoard().getHex(plot.entry().destination()), "civilian"),
                  command.maneuver() == null ? maneuvers(command, plot) : List.of(command.maneuver()),
                  command.impactTarget() == null ? null : impactRoll(command, path).getValueAsString(),
                  command.flight() != null ? List.of() : command.handling() == null ? handling(command, plot) : List.of(command.handling()),
                  flight(path.getEntity(), path), torsoOffsets(command, plot)));
        } catch (IllegalArgumentException invalid) {
            return error(400, invalid.getMessage());
        }
    }

    private boolean canFire(int id) {
        return isConnected() && snapshot != null && snapshot.units().stream()
              .anyMatch(unit -> unit.id() == id && unit.fireable())
              && !firedThisRound.contains(id);
    }

    private boolean isSensorContact(Entity unit) {
        return unit.getOwner() != null && getLocalPlayer() != null && unit.isSensorReturn(getLocalPlayer());
    }

    private boolean canDisplay(Entity unit) {
        if (unit.isHidden() && unit.getOwner() != null && unit.getOwner().isEnemyOf(getLocalPlayer())) return false;
        if (isSensorContact(unit)) return false;
        if (!hosted || !getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_DOUBLE_BLIND)
              || unit.getOwner() != null && !unit.getOwner().isEnemyOf(getLocalPlayer())) return true;
        return unit.getWhoCanSee().stream().anyMatch(viewer -> viewer.getId() == getLocalPlayerNumber());
    }

    private static VehicleFire vehicleFire(Tank tank) {
        var main = tank.hasNoTurret() ? null : new Turret(tank.getSecondaryFacing(),
              tank.canChangeSecondaryFacing() && tank.getCrew().isActive()
                    && !tank.isLocationTrulyDestroyed(tank.getLocTurret()));
        var front = tank.hasNoDualTurret() ? null : new Turret(tank.getDualTurretFacing(),
              !tank.isTurretLocked(tank.getLocTurret2()) && !tank.isLocationTrulyDestroyed(tank.getLocTurret2()));
        return new VehicleFire(main, front);
    }

    private static void validateFacing(Integer facing, Turret turret) {
        if (facing != null && (turret == null || facing < 0 || facing > 5
              || facing != turret.facing() && !turret.adjustable())) {
            throw new IllegalArgumentException("That turret cannot rotate to the selected facing.");
        }
    }

    private Tank turretVehicle(int unit, TurretOrder turrets) {
        if (!(getGame().getEntity(unit) instanceof Tank tank)) {
            throw new IllegalArgumentException("Only a vehicle can use the turret controls.");
        }
        var settings = vehicleFire(tank);
        if (turrets != null) {
            validateFacing(turrets.main(), settings.main());
            validateFacing(turrets.front(), settings.front());
        }
        return tank;
    }

    private static <T> T withTurretFacings(Tank tank, TurretOrder order, java.util.function.Supplier<T> preview) {
        if (order == null) return preview.get();
        int secondary = tank.getSecondaryFacing();
        int dual = tank.getDualTurretFacing();
        try {
            if (order.main() != null) tank.setSecondaryFacing(order.main());
            if (order.front() != null) tank.setDualTurretOffset(Math.floorMod(order.front() - tank.getFacing(), 6));
            return preview.get();
        } finally {
            if (order.main() != null) tank.setSecondaryFacing(secondary);
            if (order.front() != null) tank.setDualTurretOffset(Math.floorMod(dual - tank.getFacing(), 6));
        }
    }

    private static MekFire mekFire(Mek mek) {
        boolean active = mek.getCrew().isActive() && !mek.getAlreadyTwisted();
        var facings = active && mek.canChangeSecondaryFacing()
              ? java.util.stream.IntStream.range(0, 6).filter(mek::isValidSecondaryFacing).boxed().toList()
              : List.<Integer>of();
        var mounts = new LinkedHashMap<Integer, Directional>();
        if (mek.getCrew().isActive()) for (var gun : mek.getWeaponList()) {
            if (!gun.hasDirectionalTorsoMount() || gun.isDirectionalMountLocked() || gun.isDirectionalMountAlreadyFlipped()) continue;
            mounts.putIfAbsent(gun.getLocation(), new Directional(mek.getEquipmentNum(gun), mountLocation(mek, gun),
                  gun.getDirectionalMountFacing(), gun.hasDirectional360TorsoMount()));
        }
        return new MekFire(mek.getSecondaryFacing(), facings, active && mek.canFlipArms(), List.copyOf(mounts.values()));
    }

    private static void validateMekOrder(Entity entity, MekOrder order) {
        if (order == null) return;
        if (!(entity instanceof Mek mek)) throw new IllegalArgumentException("Select a BattleMech.");
        var options = mekFire(mek);
        if (order.mounts() != null) for (var entry : order.mounts().entrySet()) {
            Integer heading = entry.getValue();
            if (heading == null || heading < 0 || heading > 5 || options.mounts().stream().noneMatch(m ->
                  m.id() == entry.getKey() && (m.full() || heading == 0 || heading == 3))) {
                throw new IllegalArgumentException("Invalid directional mount or facing.");
            }
        }
        if (order.flipArms() && (!options.canFlip() || order.facing() != null)) {
            throw new IllegalArgumentException("This unit cannot flip its arms with that firing stance.");
        }
        if (order.facing() != null && !options.facings().contains(order.facing())) {
            throw new IllegalArgumentException("This unit cannot twist to the selected facing.");
        }
    }

    private static <T> T withMekFacing(Entity entity, MekOrder order, java.util.function.Supplier<T> preview) {
        if (order == null) return preview.get();
        int facing = entity.getSecondaryFacing();
        boolean flipped = entity.getArmsFlipped();
        var previous = new HashMap<WeaponMounted,Integer>();
        try {
            if (order.mounts() != null) for (var entry : order.mounts().entrySet()) {
                int location = entity.getEquipment(entry.getKey()).getLocation();
                for (var gun : entity.getWeaponList()) if (gun.getLocation() == location && gun.hasDirectionalTorsoMount()) {
                    previous.put(gun, gun.getDirectionalMountFacing());
                }
                megamek.common.units.DirectionalTorsoMountRules.setMountFacing(entity, location, entry.getValue());
            }
            if (order.facing() != null) entity.setSecondaryFacing(order.facing());
            if (order.flipArms()) entity.setArmsFlipped(true);
            return preview.get();
        } finally {
            if (order.facing() != null) entity.setSecondaryFacing(facing);
            previous.forEach((gun, offset) -> gun.setDirectionalMountFacing(offset));
            if (order.flipArms()) entity.setArmsFlipped(flipped);
        }
    }

    private boolean canIlluminate(Entity actor, Entity target) {
        return target != null && actor.isEnemyOf(target) && canDisplay(target) && target.getPosition() != null
              && !(actor instanceof BattlefieldSupportAsset)
              && SearchlightAttackAction.isPossible(getGame(), actor.getId(), target, null);
    }

    private List<Weapon> illuminatedPreview(Entity actor, int target, Map<Integer,Integer> ammo, Integer level,
          List<FirePick> picks, List<WeaponAttackAction> planned, boolean illuminate) {
        if (!illuminate) return plannedWeapons(actor, target, ammo, level, picks, planned);
        if (!canIlluminate(actor, getGame().getEntity(target))) throw new IllegalArgumentException("Cannot illuminate that target.");
        var action = new SearchlightAttackAction(actor.getId(), target);
        getGame().addAction(action);
        try {
            return plannedWeapons(actor, target, ammo, level, picks, planned);
        } finally {
            getGame().removeAction(action);
        }
    }

    private Reply previewVehicle(VehiclePreview request) {
        if (request == null || !gameId.equals(request.gameId()) || !canFire(request.unit())) {
            return error(409, "This unit cannot fire on the current turn.");
        }
        try {
            var entity = getGame().getEntity(request.unit());
            if (request.firingLevel() != null && !interiorFiringLevels(entity).contains(request.firingLevel())) {
                throw new IllegalArgumentException("Choose a valid interior firing level.");
            }
            validateAmmo(entity, request.ammo());
            validateMekOrder(entity, request.mek());
            var tank = request.turrets() == null ? null : turretVehicle(request.unit(), request.turrets());
            return withTurretFacings(tank, request.turrets(), () -> withMekFacing(entity, request.mek(), () -> {
                var options = request.target() == null ? List.<Weapon>of() : illuminatedPreview(entity, request.target(), request.ammo(), request.firingLevel(), request.plan(), new ArrayList<>(), request.illuminate());
                if (request.target() != null && options.isEmpty()) return error(400, "Select a visible opposing unit.");
                var target = request.target() == null ? null : getGame().getEntity(request.target());
                Integer range = target == null ? null : entity.getPosition().distance(target.getPosition());
                String sight = target == null ? null : supportDirectLos(getGame(), entity, target, request.firingLevel()).canSee()
                      ? "Line of sight clear" : "Line of sight blocked";
                return new Reply(200, new VehicleFirePreview(options, firingArcs(entity, getBoard()), range, sight, canIlluminate(entity, target)));
            }));
        } catch (IllegalArgumentException invalid) {
            return error(400, invalid.getMessage());
        }
    }

    private static List<AmmoMounted> compatibleAmmo(Entity unit, WeaponMounted weapon) {
        if (weapon.getType().hasFlag(WeaponType.F_ONE_SHOT)
              || weapon.getType().getAmmoType() == AmmoType.AmmoTypeEnum.INFANTRY) return List.of();
        return unit.getAmmo().stream().filter(bin -> bin.getLocation() != Entity.LOC_NONE
              && bin.isAmmoUsable() && AmmoType.isAmmoValid(bin, weapon.getType())
              && AmmoType.canSwitchToAmmo(weapon, bin.getType())).toList();
    }

    private static void validateAmmo(Entity unit, Map<Integer, Integer> choices) {
        if (choices == null) return;
        for (var choice : choices.entrySet()) {
            var weapon = unit.getWeaponList().stream().filter(mount -> unit.getEquipmentNum(mount) == choice.getKey())
                  .findFirst().orElse(null);
            if (weapon == null || choice.getValue() == null || compatibleAmmo(unit, weapon).stream()
                  .noneMatch(bin -> unit.getEquipmentNum(bin) == choice.getValue())) {
                throw new IllegalArgumentException("The chosen ammunition bin cannot feed that weapon.");
            }
        }
    }

    private static WeaponAttackAction weaponAction(Entity unit, int target, int weapon, Map<Integer, Integer> choices) {
        var attack = new WeaponAttackAction(unit.getId(), target, weapon);
        Integer binId = choices == null ? null : choices.get(weapon);
        if (binId != null) {
            var bin = (AmmoMounted) unit.getEquipment(binId);
            attack.setAmmoId(binId);
            attack.setAmmoCarrier(unit.getId());
            attack.setAmmoMunitionType(bin.getType().getMunitionType());
        }
        return attack;
    }

    private static WeaponModes weaponModes(WeaponMounted weapon) {
        if (!weapon.isModeSwitchable() || weapon.isInoperable() || weapon.isUsedThisRound()
              || weapon.getModesCount() < 2) return null;
        var choices = new ArrayList<ModeChoice>();
        int current = -1;
        int selected = -1;
        for (int index = 0; index < weapon.getModesCount(); index++) {
            var mode = weapon.getMode(index);
            if (mode.equals(weapon.curMode())) current = index;
            if (mode.equals(weapon.pendingMode())) selected = index;
            // The native packet treats index zero as a dump command on these mounts.
            if (index == 0 && (weapon.isDWPMounted()
                  || weapon.getEntity() instanceof BattleArmor && weapon.isBodyMounted()
                        && weapon.getType().hasFlag(WeaponType.F_MISSILE)
                        && weapon.getLinked() != null && weapon.getLinked().getUsableShotsLeft() > 0)) continue;
            String name = mode.getName();
            if (weapon.getEntity() instanceof BattleArmor
                  && weapon.getType().hasFlag(WeaponType.F_BA_INDIVIDUAL) && name.matches("[0-9]+-shot")
                  && Integer.parseInt(name.substring(0, name.indexOf('-'))) > weapon.getEntity().getTotalInternal()) continue;
            choices.add(new ModeChoice(index, mode.getDisplayableName(true), weapon.canInstantSwitch(index)));
        }
        return choices.isEmpty() ? null : new WeaponModes(current, selected < 0 ? current : selected, choices);
    }

    private static List<AmmoChoice> ammoChoices(Entity unit, WeaponMounted mount) {
        return compatibleAmmo(unit, mount).stream()
              .map(bin -> new AmmoChoice(unit.getEquipmentNum(bin), bin.getName(), bin.getUsableShotsLeft())).toList();
    }

    // Make controls available before targeting, and only to the player taking this firing turn.
    private List<GunnerySetting> gunnerySettings(Entity unit) {
        var settings = new ArrayList<GunnerySetting>();
        for (var weapon : unit.getWeaponList()) {
            var bins = ammoChoices(unit, weapon);
            var modes = weaponModes(weapon);
            var capacitor = unit.getMisc().stream()
                  .filter(item -> item.getLinked() == weapon && item.getType().hasFlag(MiscType.F_PPC_CAPACITOR))
                  .map(item -> equipmentModes(unit, item, item.getType())).findFirst().orElse(null);
            String charge = weapon.getType().hasFlag(WeaponType.F_BOMBAST_LASER) && !weapon.isInoperable()
                  && !weapon.isUsedThisRound() ? weapon.getChargeState().name() : null;
            if (bins.isEmpty() && modes == null && capacitor == null && charge == null) continue;
            var linked = weapon.getLinkedAmmo();
            settings.add(new GunnerySetting(unit.getEquipmentNum(weapon), weapon.getName(), mountLocation(unit, weapon),
                  linked == null || linked.getEntity() != unit ? null : unit.getEquipmentNum(linked), bins, modes, capacitor, charge));
        }
        return settings;
    }

    private Reply setWeaponModes(ModeOrder request) {
        if (request == null || !gameId.equals(request.gameId()) || !canFire(request.unit())) {
            return error(409, "This unit cannot change weapon modes on the current turn.");
        }
        if (request.modes() == null || request.modes().isEmpty() && (request.charges() == null || request.charges().isEmpty())) {
            return error(400, "Select a weapon mode.");
        }
        var unit = getGame().getEntity(request.unit());
        var charges = new ArrayList<WeaponMounted>();
        if (request.charges() != null) for (var change : request.charges().entrySet()) {
            var mount = unit.getWeapon(change.getKey());
            if (mount == null || !mount.getType().hasFlag(WeaponType.F_BOMBAST_LASER) || mount.isInoperable()
                  || mount.isUsedThisRound() || change.getValue() == null || mount.getChargeState().name().equals("CHARGED")) {
                return error(400, "That weapon cannot change charge state.");
            }
            if (mount.getChargeState().name().equals("CHARGING") != change.getValue()) charges.add(mount);
        }
        var weapons = new LinkedHashMap<Mounted<?>, Integer>();
        for (var change : request.modes().entrySet()) {
            var item = unit.getEquipment(change.getKey());
            if (item != null && item.getType() instanceof MiscType type && type.hasFlag(MiscType.F_PPC_CAPACITOR)
                  && item.getLinked() instanceof WeaponMounted && item.getModesCount() > 1) {
                var capacitor = equipmentModes(unit, item, type);
                if (!capacitor.enabled() || change.getValue() == null
                      || capacitor.choices().stream().noneMatch(choice -> choice.id() == change.getValue())) {
                    return error(400, "The selected capacitor mode is unavailable.");
                }
                weapons.put(item, change.getValue());
                continue;
            }
            var weapon = unit.getWeaponList().stream().filter(mount -> unit.getEquipmentNum(mount) == change.getKey())
                  .findFirst().orElse(null);
            var modes = weapon == null ? null : weaponModes(weapon);
            if (modes == null || change.getValue() == null
                  || modes.choices().stream().noneMatch(choice -> choice.id() == change.getValue())) {
                return error(400, "The selected weapon mode is unavailable.");
            }
            if (modes.selected() != change.getValue()) weapons.put(weapon, change.getValue());
        }
        for (var change : weapons.entrySet()) {
            var weapon = change.getKey();
            weapon.setMode(change.getValue());
            sendModeChange(unit.getId(), unit.getEquipmentNum(weapon), change.getValue());
        }
        for (var mount : charges) {
            sendChargeLevelChange(unit.getId(), unit.getEquipmentNum(mount), mount.switchChargeLevel());
        }
        if (!weapons.isEmpty() || !charges.isEmpty()) refresh();
        return new Reply(200, request.modes());
    }

    private static int supportFireGroups(BattlefieldSupportAsset attacker, Entity target) {
        int groups = attacker.getDamage().hits();
        if (!attacker.getPosition().equals(target.getPosition())
              || attacker.getSpecials().stream().noneMatch(special -> isSpecial(special.code(), "Swarm"))) return groups;
        boolean groundVehicle = target instanceof Tank && target.getMovementMode() != EntityMovementMode.VTOL
              || target instanceof BattlefieldSupportAsset defender && !supportVtol(defender) && !supportInfantry(defender);
        boolean conventional = target.isConventionalInfantry() || target instanceof BattlefieldSupportAsset defender
              && defender.getAssetType() == BFSAssetType.CONV_INFANTRY;
        if (attacker.getAssetType() == BFSAssetType.BATTLE_ARMOR && (target instanceof Mek || groundVehicle || conventional)) {
            return groups + 2;
        }
        return attacker.getAssetType() == BFSAssetType.CONV_INFANTRY && (target instanceof Mek || groundVehicle)
              ? groups + 1 : groups;
    }

    private static ToHitData supportFireToHit(megamek.common.game.Game game, BattlefieldSupportAsset asset, Entity target) {
        return supportFireToHit(game, asset, target, asset.getRange(), false, null);
    }

    private static ToHitData supportFireToHit(megamek.common.game.Game game, BattlefieldSupportAsset asset, Entity target, boolean tag) {
        return supportFireToHit(game, asset, target, tag ? new BFSRange(5, 9, 15) : asset.getRange(), tag, null);
    }

    private static ToHitData supportNarcToHit(megamek.common.game.Game game, BattlefieldSupportAsset asset, Entity target, Integer firingLevel) {
        if (!supportHas(asset, "NARC") || target instanceof BattlefieldSupportAsset || target == null) return null;
        return supportFireToHit(game, asset, target, new BFSRange(3, 6, 9), false, firingLevel);
    }

    private static ToHitData supportFireToHit(megamek.common.game.Game game, BattlefieldSupportAsset asset, Entity target,
                                               BFSRange range, boolean tag, Integer firingLevel) {
        if (asset.getPosition() == null || target == null || target.getPosition() == null
              || asset.getBoardId() != target.getBoardId() || !asset.isEnemyOf(target) || target.isDestroyed()) return null;
        int distance = asset.getPosition().distance(target.getPosition());
        if (distance == 0 && (tag || !supportInfantry(asset)) || range == null || distance > range.longRange()) return null;
        if (asset.getSpecials().stream().anyMatch(special -> noTurret(special.code()))
              && !ComputeArc.isInArc(asset.getPosition(), asset.getFacing(), target.getPosition(), Compute.ARC_FORWARD)) {
            return null;
        }
        var los = supportDirectLos(game, asset, target, firingLevel);
        if (!los.canSee()) return null;
        var toHit = new ToHitData(asset.isVeteranCrew() ? asset.getVeteranSkill() : asset.getSkill(), "Asset skill");
        if (distance > range.mediumRange()) toHit.addModifier(4, "long range");
        else if (distance > range.shortRange()) toHit.addModifier(2, "medium range");
        appendSupportTargetModifiers(game, asset, target, toHit);
        toHit.append(los.losModifiers(game));
        return toHit;
    }

    private static List<Integer> interiorFiringLevels(Entity unit) {
        if (!(unit instanceof BattlefieldSupportAsset asset) || !supportInfantry(asset) || !assetInterior(asset)) return List.of();
        int roof = unit.getGame().getHexOf(unit).terrainLevel(Terrains.BLDG_ELEV);
        return java.util.stream.IntStream.range(0, roof).boxed().toList();
    }

    static LosEffects supportDirectLos(megamek.common.game.Game game, Entity attacker, Entity target, Integer level) {
        var los = level == null ? LosEffects.calculateLOS(game, attacker, target)
              : LosEffects.calculateLOS(game, attacker, target, attacker.getPosition(), target.getPosition(),
                    attacker.getHeight() + level - attacker.getElevation(), attacker.getBoardId(), false);
        if (!los.canSee() && target instanceof BattlefieldSupportAsset infantry && supportInfantry(infantry)
              && assetInterior(infantry) && game.getBoard(target.getBoardId()).getBuildingAt(target.getPosition()) != null) {
            var board = game.getBoard(target.getBoardId());
            int height = attacker.getHeight() + (level == null ? 0 : level - attacker.getElevation());
            for (int floor : interiorFiringLevels(target)) {
                if (floor == target.getElevation()) continue;
                // FloorTarget normally includes the terrain elevation. The LOS calculation adds it separately.
                var floorTarget = new megamek.common.board.FloorTarget(target.getPosition(), board, floor) {
                    @Override public int getElevation() { return floor; }
                    @Override public int getHeight() { return target.getHeight(); }
                };
                var candidate = LosEffects.calculateLOS(game, attacker, floorTarget, attacker.getPosition(),
                      target.getPosition(), height, board.getBoardId(), false);
                if (candidate.canSee()) {
                    los = candidate;
                    break;
                }
            }
        }
        if (target instanceof BattlefieldSupportAsset) los.setTargetCover(LosEffects.COVER_NONE);
        if (target instanceof Mek mek && !mek.isProne() && mek.getElevation() == 0
              && game.getHexOf(mek).terrainLevel(Terrains.BLDG_ELEV) == 1) {
            los.setTargetCover(LosEffects.COVER_HORIZONTAL);
        }
        return los;
    }

    private static final String ASSET_TMM_MODIFIER = "Battlefield Support target movement";

    static ToHitData supportTargetTerrain(megamek.common.game.Game game, Entity target) {
        var hex = game.getHexOf(target);
        if (hex == null || !hex.containsTerrain(Terrains.BLDG_ELEV)) return Compute.getTargetTerrainModifier(game, target);
        int roof = hex.terrainLevel(Terrains.BLDG_ELEV);
        boolean interior = target instanceof BattlefieldSupportAsset asset ? assetInterior(asset) : target.isInBuilding();
        if (interior && target.getElevation() + target.getHeight() + 1 <= roof) {
            return new ToHitData(2, "building interior");
        }
        var terrain = Compute.getTargetTerrainModifier(game, target);
        var saved = game.getVictoryContext();
        var position = BoardLocation.of(target.getPosition(), target.getBoardId());
        if (saved != null && Boolean.TRUE.equals(saved.get(ManagedGame.urbanSmokeKey(position)))
              && hex.terrainLevel(Terrains.SMOKE) == 1 && target.getElevation() >= roof
              && target.getElevation() < roof + 2 && target.relHeight() + 1 > 2) {
            terrain.addModifier(1, "smoke above burning building");
        }
        return terrain;
    }

    private static void applyConventionalAssetTmm(megamek.common.game.Game game, BattlefieldSupportAsset defender, ToHitData toHit) {
        if (toHit.cannotSucceed() || toHit.getDesc().contains(ASSET_TMM_MODIFIER)) return;
        var terrain = Compute.getTargetTerrainModifier(game, defender);
        var movement = Compute.getTargetMovementModifier(game, defender.getId());
        if (terrain.cannotSucceed() || movement.cannotSucceed()) return;
        int nativeModifier = terrain.getValue() + movement.getValue();
        var cover = supportTargetCover(supportTargetTerrain(game, defender).getValue(),
              effectiveAssetTmm(game, defender), supportVtol(defender));
        int adjusted = cover.modifier() - nativeModifier;
        if (defender.isImmobileAsset() && !defender.isImmobile()) adjusted -= 4;
        toHit.addModifier(adjusted, ASSET_TMM_MODIFIER);
    }

    private static int effectiveAssetTmm(megamek.common.game.Game game, BattlefieldSupportAsset defender) {
        var saved = game.getVictoryContext();
        return saved != null && Objects.equals(saved.get(ManagedGame.ARTILLERY_TMM_PREFIX + defender.getId()),
              game.getRoundCount()) ? 0 : defender.getTmm();
    }

    private static void appendSupportTargetModifiers(megamek.common.game.Game game, BattlefieldSupportAsset asset,
                                                     Entity target, ToHitData toHit) {
        var terrain = supportTargetTerrain(game, target);
        if (target instanceof BattlefieldSupportAsset defender) {
            var cover = supportTargetCover(terrain.getValue(), effectiveAssetTmm(game, defender), supportVtol(defender));
            if (cover.fromTerrain()) toHit.append(terrain);
            else toHit.addModifier(cover.modifier(), "Asset target movement modifier");
            if (defender.isImmobileAsset()) toHit.addModifier(-4, "immobile Asset");
        } else {
            toHit.append(Compute.getTargetMovementModifier(game, target.getId()));
            toHit.append(terrain);
        }
        if (!supportHas(asset, "Night")) {
            toHit.append(AbstractAttackAction.nightModifiers(game, target, null, asset, true));
        }
    }

    private List<Weapon> weapons(int unit, int target, Map<Integer, Integer> choices) {
        return weapons(unit, target, choices, null);
    }

    private List<Weapon> weapons(int unit, int target, Map<Integer, Integer> choices, Integer firingLevel) {
        var attacker = getGame().getEntity(unit);
        var defender = getGame().getEntity(target);
        if (defender == null || defender.getPosition() == null || !canDisplay(defender) || !attacker.isEnemyOf(defender)) {
            return List.of();
        }
        if (supportManager != null && attacker instanceof BattlefieldSupportAsset asset) {
            if (firingLevel != null && !interiorFiringLevels(asset).contains(firingLevel)) return List.of();
            var result = supportFireToHit(getGame(), asset, defender, asset.getRange(), false, firingLevel);
            var options = new ArrayList<Weapon>();
            if (result != null) {
                if (!supportManager.artillerySpot(getLocalPlayerNumber(), unit, getGame().getRoundCount()).isEmpty()) {
                    result.addModifier(1, "artillery spotting");
                }
                var damage = asset.getDamage();
                options.add(new Weapon(SUPPORT_FIRE, "Asset fire (" + supportFireGroups(asset, defender) + " groups of " + damage.perHit() + ")",
                      result.getValueAsString(), result.getDesc(), !result.cannotSucceed() && result.getValue() <= 12,
                      0, null, null, List.of(), null, null, List.of()));
                var narc = supportNarcToHit(getGame(), asset, defender, firingLevel);
                if (narc != null) {
                    if (!supportManager.artillerySpot(getLocalPlayerNumber(), unit, getGame().getRoundCount()).isEmpty()) {
                        narc.addModifier(1, "artillery spotting");
                    }
                    options.add(new Weapon(SUPPORT_NARC, "NARC pod", narc.getValueAsString(), narc.getDesc(),
                          !narc.cannotSucceed() && narc.getValue() <= 12 && result.getValue() <= 12,
                          0, null, null, List.of(), null, null, List.of()));
                }
            }
            var indirect = supportManager.indirectAssetToHit(asset, defender);
            if (indirect != null) {
                options.add(new Weapon(SUPPORT_INDIRECT, "Asset indirect fire (" + supportSpecialValue(asset, "IF") + " groups of 5)",
                      indirect.getValueAsString(), indirect.getDesc(), !indirect.cannotSucceed() && indirect.getValue() <= 12,
                      0, null, null, List.of(), null, null, List.of()));
            }
            int launchers = supportSpecialValue(asset, "Arrow");
            if (launchers > 0 && supportManager.canFireArrow(asset, defender)) {
                for (int count = 1; count <= launchers; count++) {
                    options.add(new Weapon(SUPPORT_ARROW - count, "Arrow IV (" + count + ")", "4", "Friendly TAG",
                          true, 0, null, null, List.of(), null, null, List.of()));
                }
            }
            return options;
        }
        return attacker.getWeaponList().stream().map(mount ->
              previewMount(attacker, defender, mount, choices, null, new ArrayList<>())).toList();
    }

    private static AimingMode aimMode(Entity shooter, Entity target) {
        if (shooter.hasAimModeTargComp() && (target instanceof Mek || target instanceof Tank || target instanceof BattleArmor)) {
            return AimingMode.TARGETING_COMPUTER;
        }
        return (target.isImmobile() && (target instanceof Mek || target instanceof Tank)) || target.isBuildingEntityOrGunEmplacement()
              ? AimingMode.IMMOBILE : AimingMode.NONE;
    }

    private List<Precision> precisionOptions(Entity shooter, Entity target, WeaponMounted mount, ToHitData hit) {
        var result = new ArrayList<Precision>();
        if (getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_CALLED_SHOTS)) {
            var called = new CalledShot();
            for (int i = 1; i < CalledShot.CALLED_NUM; i++) {
                called.setCall(i);
                if (called.isValid(target) == null) result.add(new Precision("Call " + called.getDisplayableName(), null, i));
            }
        }
        var mode = aimMode(shooter, target);
        if (mode.isNone() || !Compute.allowAimedShotWith(mount, mode)) return result;
        for (int loc = 0; loc < target.locations(); loc++) {
            if (target.getInternal(loc) <= 0 || !AimedShotLocations.canAimAt(shooter, mount.getType(), target, loc)) continue;
            if (target instanceof BattleArmor && loc == BattleArmor.LOC_SQUAD) continue;
            if (target instanceof Mek mek && ((mode.isTargetingComputer() && loc == Mek.LOC_HEAD)
                  || mek.removePartialCoverHits(loc, hit.getCover(), hit.getSideTable()))) continue;
            if (target instanceof Tank tank && !visibleTankLocation(tank, loc, hit.getSideTable())) continue;
            result.add(new Precision("Aim at " + target.getLocationName(loc), loc, null));
        }
        return result;
    }

    private static boolean visibleTankLocation(Tank tank, int loc, int side) {
        if (loc == Tank.LOC_BODY || (tank.hasNoTurret() && loc == tank.getLocTurret())) return false;
        if (tank instanceof megamek.common.units.LargeSupportTank || tank instanceof megamek.common.units.SuperHeavyTank) {
            if (loc > 6) return true;
            return switch (side) {
                case ToHitData.SIDE_FRONT -> loc == Tank.LOC_FRONT || loc == 2;
                case ToHitData.SIDE_FRONT_LEFT -> loc == Tank.LOC_FRONT || loc == 3;
                case ToHitData.SIDE_FRONT_RIGHT -> loc == Tank.LOC_FRONT || loc == 2;
                case ToHitData.SIDE_REAR_LEFT -> loc == 5 || loc == 6;
                case ToHitData.SIDE_REAR_RIGHT -> loc == 4 || loc == 6;
                case ToHitData.SIDE_REAR -> loc == 4 || loc == 5 || loc == 6;
                default -> true;
            };
        }
        return !(side == ToHitData.SIDE_FRONT && loc == Tank.LOC_REAR || side == ToHitData.SIDE_REAR && loc == Tank.LOC_FRONT
              || side == ToHitData.SIDE_LEFT && loc == Tank.LOC_RIGHT || side == ToHitData.SIDE_RIGHT && loc == Tank.LOC_LEFT);
    }

    private Weapon previewMount(Entity attacker, Entity defender, WeaponMounted mount, Map<Integer,Integer> choices,
                                FirePick pick, List<WeaponAttackAction> staged) {
        int unit = attacker.getId(), target = defender.getId();
        var call = mount.getCalledShot();
        int previous = call.getCall();
        try {
            call.reset();
            int id = attacker.getEquipmentNum(mount);
            var action = weaponAction(attacker, target, id, choices);
            var preview = action.toHit(getGame());
            var precision = precisionOptions(attacker, defender, mount, preview);
            if (pick != null && (pick.aim() != null || pick.call() != null)) {
                if (precision.stream().noneMatch(p -> Objects.equals(p.aim(), pick.aim()) && Objects.equals(p.call(), pick.call()))) {
                    throw new IllegalArgumentException("That called or aimed shot is unavailable.");
                }
                if (pick.call() != null) call.setCall(pick.call());
                if (pick.aim() != null) {
                    action.setAimingMode(aimMode(attacker, defender));
                    action.setAimedLocation(pick.aim());
                }
                preview = action.toHit(getGame());
            }
            if (pick != null) staged.add(action);
            if (supportManager != null && defender instanceof BattlefieldSupportAsset asset) {
                applyConventionalAssetTmm(getGame(), asset, preview);
            }
            if (supportManager != null && !supportManager.artillerySpot(getLocalPlayerNumber(), unit, getGame().getRoundCount()).isEmpty()
                  && !attacker.getCrew().hasActiveCommandConsole() && (!attacker.isSpotting()
                        || Compute.hasTagged(attacker, attacker.getSpotTarget(getGame()), getGame()))) {
                preview.addModifier(1, "artillery spotting");
            }
            Integer selectedBin = choices == null ? null : choices.get(id);
            var ammo = selectedBin == null ? mount.getLinkedAmmo() : (AmmoMounted) attacker.getEquipment(selectedBin);
            var bins = ammoChoices(attacker, mount);
            return new Weapon(id, mount.getName(), preview.getValueAsString(), preview.getDesc(),
                  !preview.cannotSucceed() && preview.getValue() <= 12, mount.getCurrentHeat(),
                  attacker instanceof Tank && mount.getLocation() >= 0 && mount.getLocation() < attacker.locations()
                        ? attacker.getLocationName(mount.getLocation()) : null, ammo == null ? null : ammo.getUsableShotsLeft(), bins, weaponModes(mount), target, precision);
        } finally {
            call.setCall(previous);
        }
    }

    // Keep Swing's forward-arc priority and let native to-hit calculations see earlier declarations.
    private List<Weapon> plannedWeapons(Entity shooter, int target, Map<Integer,Integer> ammo, Integer level,
                                        List<FirePick> plan, List<WeaponAttackAction> staged) {
        var base = weapons(shooter.getId(), target, ammo, level);
        if (plan == null || plan.isEmpty()) return base;
        if (base.isEmpty() || shooter instanceof BattlefieldSupportAsset || plan.size() > base.size()) {
            throw new IllegalArgumentException("Select a visible opponent and conventional weapons.");
        }
        var ordered = new ArrayList<>(plan);
        var ids = new HashSet<Integer>();
        for (var pick : ordered) {
            if (pick == null || !ids.add(pick.weapon()) || base.stream().noneMatch(w -> w.id() == pick.weapon())) {
                throw new IllegalArgumentException("Assign each weapon only once.");
            }
            var defender = getGame().getEntity(pick.target());
            if (defender == null || defender.getPosition() == null || !canDisplay(defender)
                  || !shooter.isEnemyOf(defender) || defender.getBoardId() != shooter.getBoardId()) {
                throw new IllegalArgumentException("Select a visible opponent for each weapon.");
            }
        }
        ordered.sort(Comparator.comparing(p -> !ComputeArc.isInArc(shooter.getPosition(), shooter.getSecondaryFacing(),
              getGame().getEntity(p.target()), shooter.getForwardArc())));
        var previews = new LinkedHashMap<Integer,Weapon>();
        try {
            for (var pick : ordered) {
                var mount = shooter.getWeapon(pick.weapon());
                var view = previewMount(shooter, getGame().getEntity(pick.target()), mount, ammo, pick, staged);
                previews.put(pick.weapon(), view);
                getGame().addAction(staged.getLast());
            }
        } finally {
            for (var action : staged) getGame().removeAction(action);
        }
        for (var weapon : base) previews.putIfAbsent(weapon.id(), weapon);
        return List.copyOf(previews.values());
    }

    private Reply preview(int unit, int target) {
        if (!canFire(unit)) {
            return error(409, "This unit cannot fire on the current turn.");
        }
        var options = weapons(unit, target, null);
        return options.isEmpty() ? error(400, "Select a visible opposing unit.")
              : new Reply(200, options);
    }

    private static boolean mountedTag(WeaponMounted mount) {
        return mount.getType().hasFlag(WeaponType.F_TAG) && !mount.isInternalBomb();
    }

    private static boolean hasMountedTag(Entity entity) {
        return !(entity instanceof BattlefieldSupportAsset) && entity.getWeaponList().stream().anyMatch(LiveGateway::mountedTag);
    }

    private record MountedTagShot(WeaponAttackAction action, int targetNumber) {}

    private MountedTagShot mountedTagShot(Entity unit, Entity target) {
        if (target == null || target.getPosition() == null || !canDisplay(target) || !unit.isEnemyOf(target)) return null;
        MountedTagShot best = null;
        for (var mount : unit.getWeaponList()) {
            if (!mountedTag(mount) || mount.isInoperable() || mount.isUsedThisRound()) continue;
            var action = weaponAction(unit, target.getId(), unit.getEquipmentNum(mount), null);
            var toHit = action.toHit(getGame());
            if (!toHit.cannotSucceed() && toHit.getValue() <= 12 && (best == null || toHit.getValue() < best.targetNumber())) {
                best = new MountedTagShot(action, toHit.getValue());
            }
        }
        return best;
    }

    private boolean canDeclareMountedTag(Entity unit) {
        var turn = getMyTurn();
        return unit != null && getGame().getPhase().isOffboard() && isMyTurn() && turn != null
              && unit.getOwnerId() == getLocalPlayerNumber() && turn.isValidEntity(unit, getGame())
              && !phasePasses.contains(passKey(getGame().getPhase(), unit.getId())) && hasMountedTag(unit);
    }

    private List<AssetTagOption> mountedTagOptions() {
        if (!getGame().getPhase().isOffboard() || !isMyTurn()) return List.of();
        var options = new ArrayList<AssetTagOption>();
        for (var unit : getEntitiesVector()) {
            if (!canDeclareMountedTag(unit)) continue;
            var targets = new LinkedHashMap<Integer, Integer>();
            for (var target : getEntitiesVector()) {
                var shot = mountedTagShot(unit, target);
                if (shot != null) targets.put(target.getId(), shot.targetNumber());
            }
            options.add(new AssetTagOption(unit.getId(), unit.getShortName(), targets, null));
        }
        return options;
    }

    private Reply submitMountedTag(Entity unit, AssetTagOrder order) {
        if (order.round() != getGame().getRoundCount() || !canDeclareMountedTag(unit)) {
            return error(409, "This mounted TAG declaration is unavailable.");
        }
        var actions = new Vector<EntityAction>();
        if (order.target() != null) {
            var shot = mountedTagShot(unit, getGame().getEntity(order.target()));
            if (shot == null) return error(400, "Choose a visible opposing unit in TAG range.");
            actions.add(shot.action());
        }
        phasePasses.add(passKey(getGame().getPhase(), unit.getId()));
        sendAttackData(unit.getId(), actions);
        return new Reply(202, order);
    }

    private Reply submitAssetTag(AssetTagOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || !isConnected()) {
            return error(409, "TAG is unavailable.");
        }
        var unit = getGame().getEntity(order.unit());
        if (unit != null && !(unit instanceof BattlefieldSupportAsset)) return submitMountedTag(unit, order);
        if (supportManager == null) return error(409, "Support assets are unavailable.");
        if (order.target() != null) {
            var target = getGame().getEntity(order.target());
            if (target == null || !canDisplay(target)) return error(400, "Choose a visible opposing unit.");
        }
        return supportManager.declareAssetTag(getLocalPlayerNumber(), order);
    }

    private Reply submitArtillerySpot(ArtillerySpotOrder order) {
        if (order == null || supportManager == null || !gameId.equals(order.gameId()) || !isConnected()) {
            return error(409, "Artillery spotting is unavailable.");
        }
        if (firedThisRound.contains(order.unit())
              && supportManager.artillerySpot(getLocalPlayerNumber(), order.unit(), order.round()).isEmpty()) {
            return error(409, "Choose the spotting hex before committing the unit's fire.");
        }
        return supportManager.declareArtillerySpot(getLocalPlayerNumber(), order);
    }

    private Reply setupArtillery(ArtillerySetup order) {
        if (order == null || !gameId.equals(order.gameId()) || supportManager == null || !isConnected()) {
            return error(409, "Artillery setup is unavailable.");
        }
        return supportManager.setArtilleryTargets(getLocalPlayerNumber(), order);
    }

    private Reply submitMine(MineOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || supportManager == null) {
            return error(409, "Minefield placement is unavailable.");
        }
        return supportManager.placeMine(getLocalPlayerNumber(), order);
    }

    private Reply submitStrafing(StrafeOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || supportManager == null || order.id() == null
              || !order.id().matches("[0-9a-f-]{36}")) return error(400, "Invalid Strafing order or expired game.");
        return supportManager.declareStrafing(getLocalPlayerNumber(), order);
    }

    private Reply submitAerospaceDecision(AerospaceDecision decision) {
        if (!hosted || decision == null || !gameId.equals(decision.gameId()) || supportManager == null) {
            return error(409, "Hosted aerospace decisions are unavailable.");
        }
        return supportManager.hostedAerospaceDecision(getLocalPlayerNumber(), decision);
    }

    private Reply submitAirCover(AirCoverOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || supportManager == null || !isConnected()) {
            return error(409, "This interception window is unavailable.");
        }
        return supportManager.decideAirCover(getLocalPlayerNumber(), order);
    }

    private Reply submitAir(AirOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || order.id() == null
              || !order.id().matches("[0-9a-f-]{36}")) return error(400, "Invalid Strike order or expired game.");
        if (supportManager == null || !isConnected()) return error(403, "No Strike available.");
        if (order.target() != null) {
            var target = getGame().getEntity(order.target());
            if (target == null || !canDisplay(target)) return error(400, "Choose a visible opposing unit.");
        }
        return hosted ? supportManager.declareHostedAir(getLocalPlayerNumber(), order)
              : supportManager.declareAir(getLocalPlayerNumber(), order);
    }

    private Reply submitArtillery(ArtilleryOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || order.id() == null
              || !order.id().matches("[0-9a-f-]{36}")) return error(400, "Invalid Strike order or expired game.");
        if (supportManager == null || !isConnected()) return error(403, "No Strike available.");
        return supportManager.declareArtillery(getLocalPlayerNumber(), order);
    }

    private Reply submitAssetArtillery(AssetArtilleryOrder order) {
        if (order == null || supportManager == null || !gameId.equals(order.gameId()) || !canFire(order.unit())
              || supportManager.assetTagBlocksFire() || supportManager.hostedAirBlocksFire()
              || supportManager.airCoverPending(getLocalPlayerNumber())) {
            return error(409, "On-board artillery is unavailable on this turn.");
        }
        if (!supportManager.queueAssetArtillery(getLocalPlayerNumber(), order)) {
            return error(400, order.structure() ? "Choose a structure in range and line of sight."
                  : "Choose a hex seven to seventeen hexes away in the stationary Asset's front arc.");
        }
        firedThisRound.add(order.unit());
        sendAttackData(order.unit(), new Vector<>());
        return new Reply(202, order);
    }

    private Reply submitMineClear(MineClearOrder order) {
        if (order == null || supportManager == null || !gameId.equals(order.gameId()) || !canFire(order.unit())
              || supportManager.assetTagBlocksFire() || supportManager.hostedAirBlocksFire()
              || supportManager.airCoverPending(getLocalPlayerNumber())) {
            return error(409, "Mine clearance is unavailable on this firing turn.");
        }
        if (!supportManager.queueMineClear(getLocalPlayerNumber(), order)) {
            return error(400, "Choose a known minefield and an eligible missile weapon.");
        }
        firedThisRound.add(order.unit());
        var attacks = new Vector<EntityAction>();
        var spot = supportManager.conventionalArtillerySpotAction(getLocalPlayerNumber(), order.unit(), true);
        if (spot != null) attacks.add(spot);
        sendAttackData(order.unit(), attacks);
        return new Reply(202, order);
    }

    private Reply submitShot(Shot shot) {
        if (shot == null || !gameId.equals(shot.gameId()) || shot.id() == null || !shot.id().matches("[0-9a-f-]{36}")) {
            return error(400, "Invalid firing declaration or expired game.");
        }
        var prior = declarations.get(shot.id());
        if (prior != null) {
            return prior.equals(shot) ? new Reply(200, prior)
                  : error(409, "This submission ID already identifies another declaration.");
        }
        if (supportManager != null && supportManager.assetTagBlocksFire()) {
            return error(409, "Finish TAG declarations in Support Assets before committing fire.");
        }
        if (supportManager != null && supportManager.hostedAirBlocksFire()) {
            return error(409, "Finish the aerospace declarations and interceptions in Support Assets before committing fire.");
        }
        if (supportManager != null && supportManager.airCoverPending(getLocalPlayerNumber())) {
            return error(409, "Respond to the incoming Air Strike in Support Assets before committing fire.");
        }
        if (!canFire(shot.unit())) {
            return error(409, "This unit cannot fire on the current turn.");
        }
        var attacks = new Vector<EntityAction>();
        var entity = getGame().getEntity(shot.unit());
        Tank tank;
        try {
            if (shot.firingLevel() != null && !interiorFiringLevels(entity).contains(shot.firingLevel())) {
                throw new IllegalArgumentException("Choose a valid interior firing level.");
            }
            validateMekOrder(entity, shot.mek());
            validateAmmo(entity, shot.ammo());
            tank = shot.turrets() == null ? null : turretVehicle(shot.unit(), shot.turrets());
        } catch (IllegalArgumentException invalid) {
            return error(400, invalid.getMessage());
        }
        var planned = new ArrayList<WeaponAttackAction>();
        if (shot.plan() != null && !shot.plan().isEmpty() && (shot.recovery() != null || shot.spot()
              || shot.target() == null || shot.plan().size() != shot.weapons().size()
              || shot.plan().stream().anyMatch(p -> p == null || !shot.weapons().contains(p.weapon())))) {
            return error(400, "Assign one target to each selected weapon.");
        }
        if (shot.illuminate() && (shot.target() == null || shot.findClub() || shot.spot() || shot.recovery() != null)) {
            return error(400, "Select a searchlight target for a firing declaration.");
        }
        if (shot.findClub()) {
            if (!(entity instanceof Mek) || !FindClubAction.canMekFindClub(getGame(), entity.getId()) || shot.recovery() != null
                  || shot.spot() || shot.target() != null || !shot.weapons().isEmpty() || shot.mek() != null
                  || shot.turrets() != null || shot.ammo() != null || shot.firingLevel() != null) {
                return error(400, "This unit cannot find a club here.");
            }
            attacks.add(new FindClubAction(shot.unit()));
            declarations.put(shot.id(), shot);
            firedThisRound.add(shot.unit());
            sendAttackData(shot.unit(), attacks);
            return new Reply(202, shot);
        }
        if (shot.recovery() != null) {
            if (shot.spot() || shot.target() != null || !shot.weapons().isEmpty() || shot.mek() != null
                  || shot.turrets() != null || shot.ammo() != null || shot.firingLevel() != null
                  || recoveryOptions(entity).stream().noneMatch(option -> option.id() == shot.recovery())) {
                return error(400, "Select an available jam recovery instead of firing.");
            }
            EntityAction action = shot.recovery() == -1 ? new UnjamTurretAction(shot.unit())
                  : new RepairWeaponMalfunctionAction(shot.unit(), shot.recovery());
            attacks.add(action);
            declarations.put(shot.id(), shot);
            firedThisRound.add(shot.unit());
            sendAttackData(shot.unit(), attacks);
            return new Reply(202, shot);
        }
        if (shot.spot()) {
            var targetUnit = shot.target() == null ? null : getGame().getEntity(shot.target());
            if (supportManager == null || targetUnit == null || !canDisplay(targetUnit) || !shot.weapons().isEmpty()
                  || !supportManager.queueIndirectSpot(getLocalPlayerNumber(), shot.unit(), targetUnit.getId())) {
                return error(400, "Choose a visible opponent in line of sight to spot for indirect fire.");
            }
            attacks.add(new SpotAction(shot.unit(), targetUnit));
            declarations.put(shot.id(), shot);
            firedThisRound.add(shot.unit());
            sendAttackData(shot.unit(), attacks);
            return new Reply(202, shot);
        }
        if (!shot.weapons().isEmpty() || shot.target() != null) {
            if (shot.target() == null || shot.weapons().isEmpty() && !shot.illuminate()
                  || new HashSet<>(shot.weapons()).size() != shot.weapons().size()) {
                return error(400, "Select a target and at least one distinct weapon.");
            }
            List<Weapon> options;
            try {
                options = withTurretFacings(tank, shot.turrets(), () -> withMekFacing(entity, shot.mek(), () ->
                      illuminatedPreview(entity, shot.target(), shot.ammo(), shot.firingLevel(), shot.plan(), planned, shot.illuminate())));
            } catch (IllegalArgumentException invalid) {
                return error(400, invalid.getMessage());
            }
            var available = options.stream().filter(Weapon::available).map(Weapon::id).toList();
            if (!available.containsAll(shot.weapons())) {
                return error(400, "Select only weapons with a valid shot.");
            }
        }
        if (entity instanceof BattlefieldSupportAsset && !shot.weapons().isEmpty()) {
            int choice = shot.weapons().getFirst();
            boolean normal = shot.weapons().contains(SUPPORT_FIRE)
                  && (shot.weapons().size() == 1 || shot.weapons().size() == 2 && shot.weapons().contains(SUPPORT_NARC));
            boolean indirect = choice == SUPPORT_INDIRECT && shot.weapons().size() == 1;
            boolean declared = supportManager != null && (normal || indirect
                  ? supportManager.queueSupportFire(getLocalPlayerNumber(), shot.unit(), shot.target(),
                        shot.weapons().contains(SUPPORT_NARC), indirect, shot.firingLevel())
                  : shot.weapons().size() == 1 && supportManager.queueSupportArrow(getLocalPlayerNumber(), shot.unit(), shot.target(), SUPPORT_ARROW - choice));
            if (!declared) {
                return error(409, "This Asset cannot declare that shot.");
            }
            declarations.put(shot.id(), shot);
            firedThisRound.add(shot.unit());
            // The ordinary native declaration advances the turn. The server resolves Asset groups.
            sendAttackData(shot.unit(), attacks);
            return new Reply(202, shot);
        }
        if (tank != null) {
            var turrets = shot.turrets();
            if (turrets.main() != null && turrets.main() != tank.getSecondaryFacing()) {
                attacks.add(new TorsoTwistAction(shot.unit(), turrets.main()));
            }
            // Swing sends the independent front turret's offset as a native entity update.
            if (turrets.front() != null && turrets.front() != tank.getDualTurretFacing()) {
                tank.setDualTurretOffset(Math.floorMod(turrets.front() - tank.getFacing(), 6));
                sendUpdateEntity(tank);
            }
        }
        if (shot.mek() != null) {
            if (shot.mek().facing() != null && shot.mek().facing() != entity.getSecondaryFacing()) {
                attacks.add(new TorsoTwistAction(shot.unit(), shot.mek().facing()));
            }
            if (shot.mek().mounts() != null) shot.mek().mounts().forEach((id, offset) ->
                  attacks.add(new megamek.common.actions.DirectionalMountFacingAction(shot.unit(), id, offset)));
            if (shot.mek().flipArms()) attacks.add(new FlipArmsAction(shot.unit(), true));
        }
        if (shot.illuminate()) attacks.add(new SearchlightAttackAction(shot.unit(), shot.target()));
        if (supportManager != null && !(entity instanceof BattlefieldSupportAsset)) {
            var spot = supportManager.conventionalArtillerySpotAction(getLocalPlayerNumber(), shot.unit(), !shot.weapons().isEmpty());
            if (spot != null) attacks.add(spot);
        }
        for (int weapon : shot.weapons()) {
            // Native handlers consume the linked bin even when the attack specifies an ammo ID.
            // Mirror Swing's ammo change only for committed weapons, never during preview.
            Integer bin = shot.ammo() == null ? null : shot.ammo().get(weapon);
            if (bin != null) {
                if (!entity.loadWeapon(entity.getWeapon(weapon), entity.getAmmo(bin))) {
                    return error(400, "The chosen ammunition bin cannot feed that weapon.");
                }
                sendAmmoChange(entity.getId(), weapon, bin, entity.getId(), 0);
            }
            if (planned.isEmpty()) {
                attacks.add(weaponAction(entity, shot.target(), weapon, shot.ammo()));
            } else {
                var pick = shot.plan().stream().filter(p -> p.weapon() == weapon).findFirst().orElseThrow();
                int call = pick.call() == null ? CalledShot.CALLED_NONE : pick.call();
                var current = entity.getWeapon(weapon).getCalledShot();
                if (current.getCall() != call) {
                    current.setCall(call);
                    sendCalledShotChange(entity.getId(), weapon, call);
                }
            }
        }
        attacks.addAll(planned);
        declarations.put(shot.id(), shot);
        firedThisRound.add(shot.unit());
        sendAttackData(shot.unit(), attacks);
        return new Reply(202, shot);
    }

    private boolean canDeclarePhysical(int id) {
        return isConnected() && snapshot != null && snapshot.units().stream()
              .anyMatch(unit -> unit.id() == id && unit.physical())
              && !physicalThisRound.contains(id);
    }

    private LayExplosivesAttackAction demolitionAction(Entity actor) {
        if (!(actor instanceof Infantry) || actor.getPosition() == null || !actor.canLayDemolitionCharges()) return null;
        var board = getGame().getBoard(actor.getBoardId());
        if (board == null || board.getBuildingAt(actor.getPosition()) == null) return null;
        var structure = new BuildingTarget(actor.getPosition(), board, false);
        var action = new LayExplosivesAttackAction(actor.getId(), structure.getTargetType(), structure.getId());
        return action.toHit(getGame()).cannotSucceed() ? null : action;
    }

    private boolean calledBlow(Entity actor, Entity target, MiscMounted club) {
        return actor instanceof Mek && target instanceof Mek
              && !getGame().getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_CLUBS_PUNCH)
              && actor.getElevation() + getGame().getHexOf(actor).getLevel()
                    == target.getElevation() + getGame().getHexOf(target).getLevel()
              && club.getType().hasAnyFlag(MiscTypeFlag.S_SWORD, MiscTypeFlag.S_HATCHET,
                    MiscTypeFlag.S_VIBRO_SMALL, MiscTypeFlag.S_VIBRO_MEDIUM, MiscTypeFlag.S_VIBRO_LARGE,
                    MiscTypeFlag.S_MACE, MiscTypeFlag.S_LANCE, MiscTypeFlag.S_CHAIN_WHIP, MiscTypeFlag.S_RETRACTABLE_BLADE);
    }

    private List<PhysicalChoice> physicalChoices(int unit, int target) {
        var game = getGame();
        var attacker = game.getEntity(unit);
        var defender = game.getEntity(target);
        if (attacker == null || attacker.getPosition() == null || defender == null || defender.getPosition() == null
              || attacker.getBoardId() != defender.getBoardId() || !canDisplay(defender) || !attacker.isEnemyOf(defender))
            return List.of();
        var choices = new ArrayList<PhysicalChoice>();
        if (canIlluminate(attacker, defender)) {
            choices.add(new PhysicalChoice(new PhysicalOption("LIGHT", "Searchlight only", "Illuminate",
                  "Illuminate this target during the physical phase.", true), new SearchlightAttackAction(unit, target)));
        }
        if (attacker.getPosition().distance(defender.getPosition()) > 1) return choices;
        int type = defender.getTargetType();
        var extra = new ArrayList<PhysicalChoice>();
        boolean zwei = attacker instanceof BipedMek biped && biped.canZweihander()
              && ComputeArc.isInArc(attacker.getPosition(), attacker.getSecondaryFacing(), defender, attacker.getForwardArc());
        if (attacker instanceof Mek) {
            for (var attack : PhysicalAttack.values()) {
                if ((attack == PhysicalAttack.LEFT_REAR_KICK || attack == PhysicalAttack.RIGHT_REAR_KICK)
                      && !(attacker instanceof QuadMek)) continue;
                choices.add(attack.choice(game, unit, defender));
            }
            if (zwei) {
                for (int arm : List.of(PunchAttackAction.LEFT, PunchAttackAction.RIGHT)) {
                    extra.add(PhysicalChoice.of("ZWEI-" + arm, "Zweihander / " + (arm == PunchAttackAction.LEFT ? "left" : "right"),
                          PunchAttackAction.toHit(game, unit, defender, arm, true),
                          new PunchAttackAction(unit, type, target, arm, false, false, true)));
                }
            }
        }
        for (var club : attacker.getClubs()) {
            var tables = calledBlow(attacker, defender, club)
                  ? List.of(ToHitData.HIT_NORMAL, ToHitData.HIT_PUNCH, ToHitData.HIT_KICK) : List.of(ToHitData.HIT_NORMAL);
            for (int table : tables) {
                String suffix = table == ToHitData.HIT_NORMAL ? "" : table == ToHitData.HIT_PUNCH ? " / upper" : " / lower";
                String id = "CLUB-" + attacker.getEquipmentNum(club) + (suffix.isEmpty() ? "" : "-" + table);
                for (boolean both : zwei ? List.of(false, true) : List.of(false)) {
                    var roll = ClubAttackAction.toHit(game, unit, defender, club, table, both);
                    var choice = PhysicalChoice.of(id + (both ? "-ZWEI" : ""), club.getName() + suffix + (both ? " / Zweihander" : ""),
                          roll, new ClubAttackAction(unit, type, target, club, table, both));
                    if (choice.option().available() || suffix.isEmpty() && !both) choices.add(choice);
                }
            }
        }
        if (attacker instanceof ProtoMek) {
            extra.add(PhysicalChoice.of("PROTO", "ProtoMek physical", ProtoMekPhysicalAttackAction.toHit(game, unit, defender),
                  new ProtoMekPhysicalAttackAction(unit, type, target)));
        }
        if (attacker instanceof Infantry) {
            extra.add(PhysicalChoice.of("PHEROMONE", "Pheromone", PheromoneAttackAction.toHit(game, unit, defender),
                  new PheromoneAttackAction(unit, type, target)));
            extra.add(PhysicalChoice.of("TOXIN", "Toxin", ToxinAttackAction.toHit(game, unit, defender),
                  new ToxinAttackAction(unit, type, target)));
        }
        if (attacker instanceof Mek) {
            extra.add(PhysicalChoice.of("TRIP", "Trip", TripAttackAction.toHit(game, unit, defender),
                  new TripAttackAction(unit, type, target)));
            extra.add(PhysicalChoice.of("GRAPPLE", "Grapple", GrappleAttackAction.toHit(game, unit, defender),
                  new GrappleAttackAction(unit, type, target)));
            extra.add(PhysicalChoice.of("BREAK_GRAPPLE", "Break grapple", BreakGrappleAttackAction.toHit(game, unit, defender),
                  new BreakGrappleAttackAction(unit, type, target)));
            for (int leg : attacker.isProne() ? new int[]{JumpJetAttackAction.BOTH}
                  : new int[]{JumpJetAttackAction.LEFT, JumpJetAttackAction.RIGHT}) {
                var name = leg == JumpJetAttackAction.BOTH ? "Both legs" : leg == JumpJetAttackAction.LEFT ? "Left leg" : "Right leg";
                extra.add(PhysicalChoice.of("JET-" + leg, "Jump jet / " + name, JumpJetAttackAction.toHit(game, unit, defender, leg),
                      new JumpJetAttackAction(unit, type, target, leg)));
            }
            if (defender instanceof Infantry) {
                var thrash = new ThrashAttackAction(unit, defender);
                extra.add(PhysicalChoice.of("THRASH", "Thrash", thrash.toHit(game), thrash));
                var left = BrushOffAttackAction.toHit(game, unit, defender, BrushOffAttackAction.LEFT);
                var right = BrushOffAttackAction.toHit(game, unit, defender, BrushOffAttackAction.RIGHT);
                if (!left.cannotSucceed() && !right.cannotSucceed() && left.getValue() <= 12 && right.getValue() <= 12) {
                    extra.add(new PhysicalChoice(new PhysicalOption("BRUSH-BOTH", "Brush off (both arms)",
                          "Left " + left.getValueAsString() + " / Right " + right.getValueAsString(),
                          left.getDesc() + " | " + right.getDesc(), true),
                          new BrushOffAttackAction(unit, type, target, BrushOffAttackAction.BOTH)));
                }
                for (int arm : new int[]{BrushOffAttackAction.LEFT, BrushOffAttackAction.RIGHT}) {
                    extra.add(PhysicalChoice.of("BRUSH-" + arm, arm == BrushOffAttackAction.LEFT ? "Brush off (left)" : "Brush off (right)",
                          BrushOffAttackAction.toHit(game, unit, defender, arm), new BrushOffAttackAction(unit, type, target, arm)));
                }
            }
        } else if (attacker instanceof BattleArmor) {
            var claw = new BAVibroClawAttackAction(unit, type, target);
            extra.add(PhysicalChoice.of("CLAW", "Vibroclaw", claw.toHit(game), claw));
        }
        extra.stream().filter(choice -> choice.option().available()).forEach(choices::add);
        if (attacker instanceof Mek mek && (!totalWarfareRules()
              || game.getOptions().booleanOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_RETRACTABLE_BLADES))) {
            boolean left = mek.hasRetractedBlade(Mek.LOC_LEFT_ARM);
            boolean right = mek.hasRetractedBlade(Mek.LOC_RIGHT_ARM);
            if (left || right) for (var base : List.copyOf(choices)) {
                if (!(base.action() instanceof PunchAttackAction punch) || !base.option().available()) continue;
                boolean useLeft = left && punch.getArm() != PunchAttackAction.RIGHT;
                boolean useRight = right && punch.getArm() != PunchAttackAction.LEFT;
                if (useLeft) choices.add(bladeChoice(base.option(), punch, true, false));
                if (useRight) choices.add(bladeChoice(base.option(), punch, false, true));
                if (useLeft && useRight) choices.add(bladeChoice(base.option(), punch, true, true));
            }
        }
        return choices;
    }

    private static PhysicalChoice bladeChoice(PhysicalOption base, PunchAttackAction punch, boolean left, boolean right) {
        String suffix = left && right ? "both blades" : left ? "left blade" : "right blade";
        return new PhysicalChoice(new PhysicalOption(base.id() + (left ? "-L" : "") + (right ? "-R" : ""),
              base.name() + " / extend " + suffix, base.toHit(), base.modifiers(), true),
              new PunchAttackAction(punch.getEntityId(), punch.getTargetType(), punch.getTargetId(),
                    punch.getArm(), left, right, punch.isZweihandering()));
    }

    private List<PhysicalChoice> physicalChoices(int unit, int target, Integer facing) {
        if (facing == null) return physicalChoices(unit, target);
        var attacker = getGame().getEntity(unit);
        if (!physicalControls(attacker).facings().contains(facing)) return List.of();
        return withMekFacing(attacker, new MekOrder(facing, false, null), () -> physicalChoices(unit, target));
    }

    private Reply previewPhysical(int unit, int target, Integer facing) {
        if (!canDeclarePhysical(unit)) {
            return error(409, "This unit cannot make a physical attack on the current turn.");
        }
        var options = physicalChoices(unit, target, facing).stream().map(PhysicalChoice::option).toList();
        return options.isEmpty() ? error(400, "No physical actions available against this target.") : new Reply(200, options);
    }

    private Reply submitPhysical(PhysicalOrder order) {
        if (order == null || !gameId.equals(order.gameId()) || order.id() == null
              || !order.id().matches("[0-9a-f-]{36}")) {
            return error(400, "Invalid physical declaration or expired game.");
        }
        var prior = physicalOrders.get(order.id());
        if (prior != null) {
            return prior.equals(order) ? new Reply(200, prior)
                  : error(409, "This submission ID already identifies another declaration.");
        }
        if (!canDeclarePhysical(order.unit())) {
            return error(409, "This unit cannot make a physical attack on the current turn.");
        }
        var attacks = new Vector<EntityAction>();
        var entity = getGame().getEntity(order.unit());
        var controls = physicalControls(entity);
        if (order.facing() != null) {
            if (!controls.facings().contains(order.facing())) return error(400, "Invalid physical facing.");
            attacks.add(new TorsoTwistAction(order.unit(), order.facing()));
        }
        if (order.illuminate() && (order.target() == null || order.attack() == null || "LIGHT".equals(order.attack())))
            return error(400, "Choose a target for the searchlight.");
        if ("DEMOLITION".equals(order.attack())) {
            var action = demolitionAction(entity);
            if (action == null || order.target() != null || order.woods() != null || order.facing() != null)
                return error(400, "Demolition unavailable in this hex.");
            attacks.add(action);
        } else if (order.woods() != null) {
            if (order.attack() != null || order.target() != null || order.facing() != null || !controls.woods().contains(order.woods())) {
                return error(400, "Choose an available woods hex.");
            }
            var saw = entity.getMisc().stream().filter(m -> m.isReady() && m.getType().hasFlag(MiscType.F_CLUB)
                  && (m.getType().hasFlag(MiscTypeFlag.S_CHAINSAW) || m.getType().hasFlag(MiscTypeFlag.S_DUAL_SAW))).findFirst();
            if (saw.isEmpty()) return error(400, "No saw is available.");
            var coords = new Coords(order.woods().x(), order.woods().y());
            var hex = new HexTarget(coords, entity.getBoardId(), Targetable.TYPE_HEX_CLEAR);
            attacks.add(new WoodsClearingAttackAction(order.unit(), hex.getTargetType(), hex.getId(),
                  entity.getEquipmentNum(saw.get()), coords, entity.getBoardId()));
        } else if ("DODGE".equals(order.attack())) {
            if (!controls.dodge() || order.target() != null) return error(400, "Dodge unavailable.");
            attacks.add(new DodgeAction(order.unit()));
        } else if (order.attack() != null || order.target() != null) {
            if (order.attack() == null || order.target() == null) {
                return error(400, "Select an available physical action against an opposing unit.");
            }
            var available = physicalChoices(order.unit(), order.target(), order.facing());
            if (order.illuminate()) {
                var light = available.stream().filter(c -> c.option().id().equals("LIGHT")).findFirst();
                if (light.isEmpty()) return error(400, "Searchlight unavailable for this target.");
                attacks.add(light.get().action());
            }
            var choice = available.stream()
                  .filter(candidate -> candidate.option().id().equals(order.attack()) && candidate.option().available())
                  .findFirst().orElse(null);
            if (choice == null) {
                return error(400, "Select an available physical action against an opposing unit.");
            }
            attacks.add(choice.action());
            if (controls.meleeMaster() && (choice.action() instanceof KickAttackAction
                  || choice.action() instanceof PunchAttackAction punch && !punch.isZweihandering()
                  || choice.action() instanceof ClubAttackAction club && !club.isZweihandering())) {
                // Swing sends two distinct actions. The engine resolves each independently.
                var repeat = physicalChoices(order.unit(), order.target(), order.facing()).stream()
                      .filter(c -> c.option().id().equals(order.attack())).findFirst().orElseThrow();
                attacks.add(repeat.action());
            }
        }
        physicalOrders.put(order.id(), order);
        physicalThisRound.add(order.unit());
        sendAttackData(order.unit(), attacks);
        return new Reply(202, order);
    }

    private Reply acknowledgeReport(Ready ready) {
        if (ready == null || !gameId.equals(ready.gameId())) {
            return error(409, "No combat report for this game.");
        }
        GamePhase phase;
        try {
            phase = switch (Objects.requireNonNullElse(ready.report(), "firing")) {
                case "firing" -> GamePhase.FIRING_REPORT;
                case "physical" -> GamePhase.PHYSICAL_REPORT;
                default -> GamePhase.valueOf(ready.report());
            };
        } catch (IllegalArgumentException invalid) {
            return error(400, "Unknown report phase.");
        }
        if (phase.isVictory() && outcome != null && victoryPhaseReached) {
            if (getGame().getPhase().isVictory() && isConnected() && acknowledgedReports.add(phase)) sendDone(true);
            return new Reply(200, Map.of("acknowledged", true));
        }
        var entry = phaseReports.get(phase);
        if (entry == null || ready.round() != null && entry.round() != ready.round()) {
            return error(409, "No report for this round and phase.");
        }
        if (getGame().getPhase() == phase && getGame().getRoundCount() == entry.round()
              && acknowledgedReports.add(phase)) {
            sendDone(true);
        }
        return new Reply(200, Map.of("acknowledged", true));
    }

    private record ReactionWeapon(int id, String name, String roll, int heat) {}
    private record PointBlank(String token, int unit, int target, String attacker, String defender, List<ReactionWeapon> weapons) {}
    private record ReactionOrder(String gameId, String token, List<Integer> weapons) {}
    private record ServerDecision(String token, String title, boolean multiple, boolean optional, List<String> choices) {}
    private record DecisionOrder(String gameId, String token, List<Integer> choices) {}
    // Only the view crosses the browser boundary. Response indexes always refer to the original packet.
    private record WaitingDecision(ServerDecision view, java.util.function.Consumer<List<Integer>> answer) {}
    private final java.util.Deque<WaitingDecision> decisions = new java.util.ArrayDeque<>();

    private void requestDecision(String title, boolean multiple, boolean optional, List<String> choices,
                                 java.util.function.Consumer<List<Integer>> answer) {
        if (choices.isEmpty()) {
            answer.accept(List.of());
            return;
        }
        decisions.addLast(new WaitingDecision(new ServerDecision(UUID.randomUUID().toString(), title, multiple, optional,
              List.copyOf(choices)), answer));
    }

    private String contactLabel(Entity unit) {
        return unit != null && unit.getPosition() != null && canDisplay(unit)
              ? unit.getShortName() + " #" + unit.getId() + " at " + unit.getPosition().getBoardNum() : "Unknown contact";
    }

    private void receiveDecision(Packet packet) throws InvalidPacketDataException {
        var type = packet.getPacketCommand(0);
        var choices = new ArrayList<String>();
        if (type == PacketCommand.CFR_DOMINO_EFFECT) {
            var unit = getGame().getEntity(packet.getIntValue(1));
            if (unit == null || unit.getOwnerId() != getLocalPlayerNumber() || unit.getPosition() == null) {
                sendDominoCFRResponse(null);
                return;
            }
            var paths = new ArrayList<MovePath>();
            megamek.common.rules.RulesManager rules = totalWarfareRules()
                  ? new megamek.common.rules.totalwarfare.TWRulesManager() : new megamek.common.rules.core.CoreRulesManager();
            var movement = rules.getRulesMovement();
            for (var step : List.of(MoveStepType.FORWARDS, MoveStepType.BACKWARDS)) {
                var path = new MovePath(getGame(), unit);
                path.addStep(step, !movement.getDominoDisplacementCostsMP());
                path.compile(getGame(), unit, false);
                boolean forward = step == MoveStepType.FORWARDS;
                if (movement.isDominoMoveLegal(packet.getIntValue(2), unit, path, forward)) {
                    paths.add(path);
                    choices.add((forward ? "Forward" : "Backward") + " to " + path.getFinalCoords().getBoardNum()
                          + " / " + path.getMpUsed() + " MP");
                }
            }
            requestDecision("Displacement / " + unit.getShortName(), false, true, choices,
                  picks -> sendDominoCFRResponse(picks.isEmpty() ? null : paths.get(picks.getFirst())));
        } else if (type == PacketCommand.CFR_AMS_ASSIGN || type == PacketCommand.CFR_APDS_ASSIGN) {
            boolean ams = type == PacketCommand.CFR_AMS_ASSIGN;
            var defender = getGame().getEntity(packet.getIntValue(1));
            if (defender == null || defender.getOwnerId() != getLocalPlayerNumber()) {
                if (ams) sendAMSAssignCFRResponse(null);
                else sendAPDSAssignCFRResponse(null);
                return;
            }
            var distances = ams ? List.<Integer>of() : packet.getIntList(2);
            for (var action : packet.getWeaponAttackActionList(3)) {
                var source = getGame().getEntity(action.getEntityId());
                int i = choices.size();
                var mount = source == null || !canDisplay(source) ? null : source.getEquipment(action.getWeaponId());
                choices.add((i+1) + ". " + contactLabel(source) + (mount == null ? "" : " / " + mount.getDesc())
                      + (i < distances.size() ? " / range " + distances.get(i) : ""));
            }
            String title = (ams ? "AMS #" + packet.getIntValue(2) : "APDS") + " / " + contactLabel(defender);
            requestDecision(title, ams, true, choices, picks -> {
                if (ams) sendAMSAssignCFRResponse(picks.isEmpty() ? null : picks.stream().mapToInt(Integer::intValue).toArray());
                else sendAPDSAssignCFRResponse(picks.isEmpty() ? null : picks.getFirst());
            });
        } else if (type == PacketCommand.CFR_TELEGUIDED_TARGET || type == PacketCommand.CFR_TAG_TARGET) {
            boolean tag = type == PacketCommand.CFR_TAG_TARGET;
            var ids = packet.getIntList(1);
            var details = packet.getIntList(2);
            for (int i = 0; i < ids.size(); i++) {
                var target = tag && i < details.size() ? getGame().getTarget(details.get(i), ids.get(i)) : getGame().getEntity(ids.get(i));
                String label = target instanceof Entity e ? contactLabel(e)
                      : target == null ? "Unknown contact" : target.getDisplayName();
                choices.add((i+1) + ". " + label + (!tag && i < details.size() ? " / " + details.get(i) + "+" : ""));
            }
            requestDecision(tag ? "Choose TAG target" : "Choose teleguided target", false, false, choices, picks -> {
                int index = picks.isEmpty() ? 0 : picks.getFirst();
                if (tag) sendTAGTargetCFRResponse(index);
                else sendTelemissileTargetCFRResponse(index);
            });
        }
    }

    private Reply decide(DecisionOrder order) {
        var pending = decisions.peekFirst();
        if (pending == null || order == null || !isConnected() || !gameId.equals(order.gameId())
              || !pending.view().token().equals(order.token())) return error(409, "This request is no longer active.");
        var picks = order.choices();
        var view = pending.view();
        if (picks == null || !view.optional() && picks.isEmpty() || !view.multiple() && picks.size() > 1
              || picks.stream().anyMatch(i -> i == null || i < 0 || i >= view.choices().size())
              || new HashSet<>(picks).size() != picks.size()) return error(400, "Select a valid response.");
        pending.answer().accept(picks);
        decisions.removeFirst();
        refresh();
        return new Reply(202, Map.of("accepted", true));
    }

    private PointBlank pointBlank;

    private static WeaponAttackAction reactionAttack(Entity actor, Entity target, int id) {
        var action = weaponAction(actor, target.getId(), id, null);
        action.setPointblankShot(true);
        return action;
    }

    private List<ReactionWeapon> reactionWeapons(Entity actor, Entity target) {
        var options = new ArrayList<ReactionWeapon>();
        for (var mount : actor.getWeaponList()) {
            if (mount.isUsedThisRound() || !mount.canFire()) continue;
            int id = actor.getEquipmentNum(mount);
            var hit = reactionAttack(actor, target, id).toHit(getGame());
            if (!hit.cannotSucceed() && hit.getValue() <= 12) {
                options.add(new ReactionWeapon(id, mount.getName(), hit.getValueAsString(), mount.getCurrentHeat()));
            }
        }
        return options;
    }

    private Reply react(ReactionOrder order) {
        var request = pointBlank;
        if (request == null || order == null || !gameId.equals(order.gameId()) || !request.token().equals(order.token())
              || order.weapons() == null) return error(409, "This reaction has expired.");
        if (order.weapons().isEmpty()) {
            sendHiddenPBSCFRResponse(null);
        } else {
            var actor = getGame().getEntity(request.unit());
            var target = getGame().getEntity(request.target());
            if (actor == null || actor.getOwnerId() != getLocalPlayerNumber() || target == null) return error(409, "Decline this reaction.");
            var valid = new HashSet<Integer>();
            for (var choice : reactionWeapons(actor, target)) valid.add(choice.id());
            var attacks = new Vector<EntityAction>();
            for (var id : order.weapons()) {
                if (!valid.remove(id)) return error(409, "Invalid or repeated point-blank selection.");
                attacks.add(reactionAttack(actor, target, id));
            }
            // TWGameManager waits for acceptance first, then for the attack vector.
            sendHiddenPBSCFRResponse(new Vector<>());
            sendHiddenPBSCFRResponse(attacks);
        }
        pointBlank = null;
        refresh();
        return new Reply(202, Map.of("accepted", true));
    }

    private record BuildingOrder(int id, String name, boolean defending, List<GhostOption> units, int crew, boolean withdraw) {}
    private record Commitment(List<Integer> units, int crew, boolean withdraw) {}

    private List<BuildingOrder> buildingOrders() {
        var game = getGame();
        var player = getLocalPlayer();
        return InfantryActionStrengths.stakes(game, player).stream().map(building -> {
            boolean defending = InfantryActionStrengths.defends(player, building);
            var units = InfantryActionStrengths.unengagedFriendlyInfantryInside(game, player, building).stream()
                  .map(e -> new GhostOption(e.getId(), e.getShortName() + " #" + e.getId())).toList();
            boolean withdraw = defending ? InfantryActionStrengths.canWithdrawDefence(game, player, building)
                  : InfantryActionStrengths.engaged(game, building, true).stream().anyMatch(e -> e.getOwnerId() == player.getId());
            return new BuildingOrder(building.getId(), building.getShortName() + " #" + building.getId(), defending,
                  units, defending ? InfantryActionStrengths.crewAvailableToCommit(building) : 0, withdraw);
        }).toList();
    }

    private boolean prepareCommitments(Map<Integer,Commitment> orders, List<Runnable> actions) {
        if (orders == null || orders.isEmpty()) return true;
        int count = 0;
        var used = new HashSet<Integer>();
        for (var building : buildingOrders()) {
            var order = orders.get(building.id());
            if (order == null) continue;
            if (order.units() == null || order.crew() < 0 || order.crew() > building.crew()
                  || order.withdraw() && (!building.withdraw() || order.crew() != 0 || !order.units().isEmpty())) return false;
            for (var id : order.units()) {
                if (id == null || !used.add(id) || building.units().stream().noneMatch(unit -> unit.id() == id)) return false;
            }
            var declaration = new megamek.common.InfantryActionDeclaration(getLocalPlayerNumber(), building.id(),
                  order.units(), order.crew(), order.withdraw());
            actions.add(() -> sendInfantryActionDeclaration(declaration));
            count++;
        }
        return count == orders.size();
    }

    private record ScannerChoice(int id, String name, boolean pending) {}
    private record ScanOrder(Integer target, Integer x, Integer y, boolean withdraw) {}

    private boolean prepareScans(Map<Integer,ScanOrder> orders, List<Runnable> actions) {
        if (orders == null || orders.isEmpty()) return true;
        var game = getGame();
        var rules = ScanMission.scanningRules(game);
        for (var entry : orders.entrySet()) {
            var scanner = game.getEntity(entry.getKey());
            var order = entry.getValue();
            if (scanner == null || order == null || scanner.getOwnerId() != getLocalPlayerNumber()
                  || !ScanMission.canOrderScan(scanner)) return false;
            int id = scanner.getId();
            if (order.withdraw()) {
                if (scanner.getPendingScan() == null) return false;
                actions.add(() -> sendScanWithdraw(id));
                continue;
            }
            Targetable target;
            megamek.common.actions.ScanAction scan;
            if (order.target() != null) {
                var unit = game.getEntity(order.target());
                if (unit == null || unit == scanner || unit.getBoardId() != scanner.getBoardId()
                      || unit.getPosition() == null || !canDisplay(unit)) return false;
                target = unit;
                scan = new megamek.common.actions.ScanAction(id, unit.getId());
            } else {
                if (order.x() == null || order.y() == null) return false;
                var pos = new Coords(order.x(), order.y());
                if (!game.getBoard(scanner.getBoardId()).contains(pos)) return false;
                target = new HexTarget(pos, scanner.getBoardId(), Targetable.TYPE_HEX_CLEAR);
                scan = new megamek.common.actions.ScanAction(id, pos, scanner.getBoardId());
            }
            if (rules.scanTargetRoll(scanner, target).getValue() == megamek.common.rolls.TargetRoll.IMPOSSIBLE
                  || RulesScanning.scanDistance(scanner, target) > rules.scanningRange(scanner, target)
                  || (!RulesScanning.occupiesTargetBuilding(scanner, target)
                        && !megamek.common.LosEffects.calculateLOS(game, scanner, target).canSee())) return false;
            actions.add(() -> sendScanOrder(scan));
        }
        return true;
    }

    private record Declaration(String key, String label, Map<String,String> choices) {}
    private record EndOption(Declaration view, Map<String,Runnable> actions) {}
    private static void addDeclaration(List<EndOption> options, String key, String label, String choice, Runnable action) {
        options.add(new EndOption(new Declaration(key, label, Map.of("yes", choice)), Map.of("yes", action)));
    }

    private List<EndOption> endOptions() {
        var options = new ArrayList<EndOption>();
        for (var unit : getEntitiesVector()) {
            if (unit.getOwnerId() != getLocalPlayerNumber() || !unit.isDeployed() || unit.isDestroyed()) continue;
            int id = unit.getId();
            String name = unit.getShortName() + " #" + id;
            if (unit.canAnnounceAbandon()) {
                addDeclaration(options, "abandon/" + id, name, "Announce crew abandonment", () -> sendUnitAbandonmentAnnouncement(id));
            }
            if (unit.hasVariableRangeTargeting()) {
                var pending = unit.getPendingVariableRangeTargetingMode();
                var effective = pending == null ? unit.getVariableRangeTargetingMode() : pending;
                var next = effective.isLong() ? megamek.common.enums.VariableRangeTargetingMode.SHORT
                      : megamek.common.enums.VariableRangeTargetingMode.LONG;
                addDeclaration(options, "range/" + id, name + " / targeting " + effective,
                      "Switch to " + next, () -> sendVariableRangeTargetingModeChange(id, next));
            }
            if (unit.hasMinesweeper()) for (var mount : unit.getMisc()) {
                if (!mount.isOperable() || !mount.getType().hasFlag(MiscType.F_MINESWEEPER)) continue;
                var effective = mount.pendingMode().equals("None") ? mount.curMode() : mount.pendingMode();
                int index = unit.getEquipmentNum(mount);
                String desired = effective.isOff() ? "On" : "Off";
                for (int i = 0; i < mount.getModesCount(); i++) {
                    if (!mount.getMode(i).equals(desired)) continue;
                    int mode = i;
                    addDeclaration(options, "sweep/" + id + "/" + index, name + " / " + mountLocation(unit, mount),
                          "Minesweeper " + desired, () -> sendModeChange(id, index, mode));
                }
            }
            if (megamek.common.equipment.BridgeLayerLogic.canDeclareBridgeDeploy(unit, getGame())) {
                var choices = new LinkedHashMap<String,String>();
                var actions = new HashMap<String,Runnable>();
                for (var mount : megamek.common.equipment.BridgeLayerLogic.getDeployableBridgeLayers(unit)) {
                    int index = unit.getEquipmentNum(mount);
                    choices.put("" + index, "Deploy bridge / " + mountLocation(unit, mount));
                    actions.put("" + index, () -> sendDeployBridge(id, index));
                }
                options.add(new EndOption(new Declaration("bridge/" + id, name + " toward "
                      + unit.getPosition().translated(unit.getFacing()).getBoardNum(), choices), actions));
            }
        }
        for (var board : getGame().getBoards().values()) for (var building : board.getBuildingsVector()) {
            for (var charge : building.getDemolitionCharges()) if (charge.playerId == getLocalPlayerNumber()) {
                addDeclaration(options, "charge/" + charge.uuid, building.getName() + " " + charge.pos.getBoardNum(),
                      "Detonate charge (" + charge.damage + ")", () -> sendExplodeBuilding(charge));
            }
        }
        return options;
    }

    private PreOrders preOrders(GamePhase phase) {
        if (phase.isPreEndDeclarations() && canPass(phase)) {
            var options = endOptions();
            var buildings = buildingOrders();
            var scanners = getEntitiesVector().stream().filter(e -> e.getOwnerId() == getLocalPlayerNumber() && ScanMission.canOrderScan(e))
                  .map(e -> new ScannerChoice(e.getId(), e.getShortName() + " #" + e.getId(), e.getPendingScan() != null)).toList();
            return options.isEmpty() && buildings.isEmpty() && scanners.isEmpty() ? null : new PreOrders(getFirstEntityNum(), "End of round", false, false,
                  List.of(), List.of(), options.stream().map(EndOption::view).toList(), buildings, scanners);
        }
        if (!(phase.isPremovement() || phase.isPreFiring()) || !canPass(phase)) return null;
        var source = getGame().getEntity(getFirstEntityNum());
        if (source == null || source.getOwnerId() != getLocalPlayerNumber() || source.getPosition() == null) return null;
        var gear = new ArrayList<GhostOption>();
        var targets = new ArrayList<GhostOption>();
        if (phase.isPreFiring() && getGame().usesStandardGhostTargetMode()) {
            for (var item : source.getMisc()) {
                if (source.isGhostTargetCapable(item)) gear.add(new GhostOption(source.getEquipmentNum(item), item.getName()));
            }
            if (source instanceof Mek mek && (mek.getCockpitType() == Mek.COCKPIT_COMMAND_CONSOLE
                  || mek.getCockpitType() == Mek.COCKPIT_SUPERHEAVY_COMMAND_CONSOLE
                  || mek.getCockpitType() == Mek.COCKPIT_SMALL_COMMAND_CONSOLE)) {
                gear.add(new GhostOption(megamek.common.actions.GhostTargetAction.CCC_EQUIPMENT_ID, "Command console"));
            }
            if (!gear.isEmpty()) for (var other : getEntitiesVector()) {
                if (!other.isDeployed() || other.isDestroyed() || other.getPosition() == null || !canDisplay(other)
                      || other.getBoardId() != source.getBoardId() || other.isConventionalInfantry()
                      || source.getPosition().distance(other.getPosition()) > 6) continue;
                targets.add(new GhostOption(other.getId(), (source.isEnemyOf(other) ? "Jam " : "Protect ")
                      + other.getShortName() + " #" + other.getId()));
            }
        }
        return !source.isHidden() && gear.isEmpty() ? null : new PreOrders(source.getId(), source.getShortName(),
              source.isHidden(), !source.getHiddenActivationPhase().isUnknown(), gear, targets, List.of(), List.of(), List.of());
    }

    private record Objective(int x, int y, int radius, int points) {}

    @SuppressWarnings("deprecation") // Client.sendDeployGroundObjects uses the legacy single-board map.
    private List<Objective> objectives() {
        var markers = new ArrayList<Objective>();
        getGame().getGroundObjects().forEach((pos, items) -> {
            for (var item : items) if (item instanceof ObjectiveMarker marker && !marker.isDestroyed()) {
                markers.add(new Objective(pos.getX(), pos.getY(), marker.getControlRadius(), marker.getVictoryPointValue()));
            }
        });
        return markers;
    }

    @SuppressWarnings("deprecation")
    private boolean deployObjectives(List<Objective> orders) {
        Map<Coords,List<ICarryable>> objects = new HashMap<>(getGame().getGroundObjects());
        if (orders != null) for (var order : orders) {
            if (order == null || order.radius() < 0 || order.radius() > ObjectiveMarker.MAX_CONTROL_RADIUS
                  || order.points() < 0) return false;
            var pos = new Coords(order.x(), order.y());
            if (!getBoard().contains(pos)) return false;
            var at = new ArrayList<ICarryable>(objects.getOrDefault(pos, List.of()));
            if (at.stream().anyMatch(ObjectiveMarker.class::isInstance)) return false;
            var marker = new ObjectiveMarker();
            marker.setOwnerId(getLocalPlayerNumber());
            marker.setName("Objective " + pos.getBoardNum());
            marker.setControlRadius(order.radius());
            marker.setVictoryPointValue(order.points());
            at.add(marker);
            objects.put(pos, at);
        }
        sendDeployGroundObjects(objects);
        return true;
    }

    private record MapChoice(int id, String name, int count, boolean density, boolean setting,
                             boolean depth, List<AmmoChoice> ammo) {}
    private record MapOrders(int unit, String title, List<MapChoice> choices) {}
    private record Placement(int x, int y, int id, int density, int setting, int depth, Integer ammo) {}

    private MapOrders mapOrders(GamePhase phase) {
        if (!canPass(phase)) return null;
        var choices = new ArrayList<MapChoice>();
        var player = getLocalPlayer();
        if (phase == GamePhase.SET_ARTILLERY_AUTO_HIT_HEXES) {
            var options = getGame().getOptions();
            int area = options.intOption(OptionsConstants.ADVANCED_COMBAT_MAP_AREA_PREDESIGNATE);
            int per = options.intOption(OptionsConstants.ADVANCED_COMBAT_NUM_HEXES_PREDESIGNATE);
            int cap = (int) Math.ceil((double) getBoard().getWidth() * getBoard().getHeight() / Math.max(1, area)) * per;
            choices.add(new MapChoice(0, "Pre-designated hex", cap, false, false, false, List.of()));
            return new MapOrders(Entity.NONE, "Artillery pre-designation", choices);
        }
        if (phase == GamePhase.DEPLOY_MINEFIELDS) {
            for (int id = 0; id < Minefield.TYPE_SIZE; id++) {
                int count = player.getMinefieldCount(id);
                if (count <= 0) continue;
                choices.add(new MapChoice(id, Minefield.getDisplayableName(id), count,
                      id != Minefield.TYPE_EMP && id != Minefield.TYPE_TRIPWIRE && id != Minefield.TYPE_PITFALL,
                      id == Minefield.TYPE_VIBRABOMB || id == Minefield.TYPE_EMP,
                      id == Minefield.TYPE_CONVENTIONAL, List.of()));
            }
            if (player.getNbrFortifiedHexes() > 0)
                choices.add(new MapChoice(-1, "Fortification", player.getNbrFortifiedHexes(), false, false, false, List.of()));
            var cargo = player.getGroundObjectsToPlace();
            for (int i = 0; i < cargo.size(); i++)
                choices.add(new MapChoice(-2-i, cargo.get(i).generalName(), 1, false, false, false, List.of()));
            return new MapOrders(Entity.NONE, "Field deployment", choices);
        }
        if (phase != GamePhase.TARGETING) return null;
        var actor = getGame().getEntity(getFirstEntityNum());
        if (actor == null || actor.getOwnerId() != getLocalPlayerNumber() || !getMyTurn().isValidEntity(actor, getGame())) return null;
        for (var mount : actor.getWeaponList()) {
            if (mount.isInoperable() || mount.isUsedThisRound()) continue;
            if (mount.getType().hasFlag(WeaponType.F_ARTILLERY) || mount.isInBearingsOnlyMode()
                  || mount.getType() instanceof megamek.common.weapons.capitalWeapons.CapitalMissileWeapon)
                choices.add(new MapChoice(actor.getEquipmentNum(mount), mount.getName(), 1, false, false, false,
                      ammoChoices(actor, mount)));
        }
        return new MapOrders(actor.getId(), "Targeting / " + actor.getShortName(), choices);
    }

    private Reply submitMapOrders(PhasePass pass, MapOrders orders) {
        if (pass.unit() == null || pass.unit() != orders.unit() || pass.placements() == null)
            return error(409, "Review orders for the current turn.");
        var board = getBoard();
        var player = getLocalPlayer();
        var mines = new Vector<Minefield>();
        var forts = new Vector<BoardLocation>();
        var cargo = new LinkedHashMap<Integer,Coords>();
        var hits = new megamek.common.containers.PlayerIDAndList<BoardLocation>();
        hits.setPlayerID(player.getId());
        var attacks = new Vector<EntityAction>();
        var counts = new HashMap<Integer,Integer>();
        var occupied = new HashSet<String>();
        for (var item : pass.placements()) {
            if (item == null) return error(400, "Missing placement.");
            var pos = new Coords(item.x(), item.y());
            int id = item.id();
            var choice = orders.choices().stream().filter(c -> c.id() == id).findFirst().orElse(null);
            if (!board.contains(pos) || choice == null || counts.merge(id, 1, Integer::sum) > choice.count()
                  || !occupied.add(id + ":" + pos))
                return error(400, "Check the selected hex, available quantity and duplicate orders.");
            var location = BoardLocation.of(pos, board.getBoardId());
            var hex = board.getHex(pos);
            if (pass.phase() == GamePhase.SET_ARTILLERY_AUTO_HIT_HEXES) {
                hits.add(location);
            } else if (pass.phase() == GamePhase.TARGETING) {
                var target = new HexTarget(pos, board.getBoardId(), Targetable.TYPE_HEX_ARTILLERY);
                var attack = new megamek.common.actions.ArtilleryAttackAction(orders.unit(), target.getTargetType(),
                      target.getId(), id, getGame());
                if (!choice.ammo().isEmpty() || item.ammo() != null) {
                    if (item.ammo() == null || choice.ammo().stream().noneMatch(a -> a.id() == item.ammo()))
                        return error(400, "Select an available ammunition bin.");
                    var bin = (AmmoMounted) getGame().getEntity(orders.unit()).getEquipment(item.ammo());
                    attack.setAmmoId(item.ammo());
                    attack.setAmmoCarrier(orders.unit());
                    attack.setAmmoMunitionType(bin.getType().getMunitionType());
                }
                var hit = attack.toHit(getGame());
                if (hit.getValue() == megamek.common.rolls.TargetRoll.IMPOSSIBLE)
                    return error(400, choice.name() + " / " + pos.getBoardNum() + " / " + hit.getDesc());
                attacks.add(attack);
            } else if (id == -1) {
                if (hex.containsTerrain(Terrains.FORTIFIED) || !MoveStep.isFortifiableTerrain(hex)
                      || !board.isLegalDeployment(pos, player)) return error(400, "Fortify legal terrain in your deployment zone.");
                forts.add(location);
            } else if (id < -1) {
                cargo.put(-2-id, pos);
            } else {
                boolean water = hex.containsTerrain(Terrains.WATER);
                if (!hex.canPlaceMinefield(id) || water && !choice.depth() && id != Minefield.TYPE_INFERNO)
                    return error(400, "Invalid terrain at " + pos.getBoardNum());
                if (getGame().getMinefields(pos).stream().anyMatch(m -> m.getType() == id))
                    return error(400, "That type is already present at " + pos.getBoardNum());
                if (choice.density() && (item.density() < 5 || item.density() > 30 || item.density() % 5 != 0))
                    return error(400, "Density must be 5 to 30 in increments of 5.");
                if (choice.setting() && (item.setting() < 10 || item.setting() > 200))
                    return error(400, "Set a weight between 10 and 200.");
                if (item.depth() < 0 || item.depth() > (water && choice.depth() ? hex.depth() : 0))
                    return error(400, "Check depth at " + pos.getBoardNum());
                mines.add(Minefield.createMinefield(pos, player.getId(), id, choice.density() ? item.density() : 5,
                      choice.setting() ? item.setting() : choice.density() ? 0 : 5, water, item.depth()));
            }
        }
        // Validate the complete draft before consuming inventory or sending any packets.
        phasePasses.add(passKey(pass.phase(), orders.unit()));
        if (pass.phase() == GamePhase.TARGETING) {
            sendAttackData(orders.unit(), attacks);
        } else if (pass.phase() == GamePhase.SET_ARTILLERY_AUTO_HIT_HEXES) {
            player.setArtyAutoHitHexes(hits);
            sendArtyAutoHitHexes(hits);
            sendPlayerInfo();
        } else {
            for (var mine : mines) {
                player.setMinefieldCount(mine.getType(), player.getMinefieldCount(mine.getType()) - 1);
                getGame().addMinefield(mine);
            }
            player.setNbrFortifiedHexes(player.getNbrFortifiedHexes() - forts.size());
            cargo.keySet().stream().sorted(Comparator.reverseOrder()).forEach(index ->
                  getGame().placeGroundObject(cargo.get(index), player.getGroundObjectsToPlace().remove(index.intValue())));
            sendDeployGroundObjects(getGame().getGroundObjects());
            sendDeployFortifications(forts);
            sendDeployMinefields(mines);
            sendPlayerInfo();
        }
        refresh();
        return new Reply(202, Map.of("accepted", true));
    }

    private int phaseActor(GamePhase phase) {
        return phase == GamePhase.SET_ARTILLERY_AUTO_HIT_HEXES || phase == GamePhase.DEPLOY_MINEFIELDS
              ? Entity.NONE : getFirstEntityNum();
    }

    private boolean canPass(GamePhase phase) {
        return (phase.isVictorySetup() || phase == GamePhase.PREMOVEMENT || phase.isPreFiring() || phase.isPreEndDeclarations()
              || phase.isOffboard() || phase == GamePhase.TARGETING
              || phase == GamePhase.SET_ARTILLERY_AUTO_HIT_HEXES || phase == GamePhase.DEPLOY_MINEFIELDS)
              && isMyTurn() && !phasePasses.contains(passKey(phase, phaseActor(phase)));
    }

    private static String passKey(GamePhase phase, int unit) {
        return phase.name() + ":" + unit;
    }

    private Reply passPhase(PhasePass pass) {
        if (pass == null || !gameId.equals(pass.gameId()) || pass.round() != getGame().getRoundCount()
              || pass.phase() != getGame().getPhase() || !canPass(pass.phase())) {
            return error(409, "This phase is no longer waiting for your orders.");
        }
        var map = mapOrders(pass.phase());
        if (map != null) return submitMapOrders(pass, map);
        if (pass.placements() != null || pass.phase() == GamePhase.TARGETING)
            return error(409, "Wait for the active unit.");
        int unit = getFirstEntityNum();
        var ghosts = pass.ghosts() == null ? Map.<Integer,Integer>of() : pass.ghosts();
        if (pass.unit() != null && pass.unit() != unit) return error(409, "The active unit changed.");
        var declarations = pass.declarations() == null ? Map.<String,String>of() : pass.declarations();
        if (!declarations.isEmpty() || pass.buildings() != null && !pass.buildings().isEmpty()
              || pass.scans() != null && !pass.scans().isEmpty()) {
            if (!pass.phase().isPreEndDeclarations() || pass.unit() == null || !ghosts.isEmpty() || pass.reveal() != null)
                return error(409, "End-of-round declarations are unavailable.");
            var options = endOptions();
            var actions = new ArrayList<Runnable>();
            for (var option : options) {
                var value = declarations.get(option.view().key());
                if (value != null && option.actions().containsKey(value)) actions.add(option.actions().get(value));
            }
            if (actions.size() != declarations.size() || !prepareCommitments(pass.buildings(), actions))
                return error(409, "Recheck end-of-round declarations.");
            if (!prepareScans(pass.scans(), actions)) return error(409, "Check the scan target, range and line of sight.");
            actions.forEach(Runnable::run);
        }
        if (!ghosts.isEmpty() || pass.reveal() != null) {
            var options = preOrders(pass.phase());
            if (options == null || pass.unit() == null || (pass.reveal() != null && !options.hidden())) {
                return error(409, "These orders are unavailable.");
            }
            for (var entry : ghosts.entrySet()) {
                if (entry.getValue() == null || options.gear().stream().noneMatch(item -> item.id() == entry.getKey())
                      || options.targets().stream().noneMatch(item -> item.id() == entry.getValue())) {
                    return error(409, "That ghost target assignment is unavailable.");
                }
            }
            if (pass.reveal() != null) sendActivateHidden(unit, !pass.reveal() ? GamePhase.UNKNOWN
                  : pass.phase().isPremovement() ? GamePhase.MOVEMENT : GamePhase.FIRING);
            ghosts.forEach((equipment, target) -> sendGhostTargetAction(unit, equipment, target));
        }
        if (pass.phase().isVictorySetup()) {
            if (!deployObjectives(pass.objectives())) return error(409, "Choose an empty objective hex and valid settings.");
            phasePasses.add(passKey(pass.phase(), unit));
            refresh();
            return new Reply(202, Map.of("accepted", true));
        }
        phasePasses.add(passKey(pass.phase(), unit));
        if (pass.phase().isPreEndDeclarations() || pass.phase().isOffboard()) {
            sendAttackData(unit, new Vector<>());
        } else if (unit == Entity.NONE) {
            sendDone(true);
        } else {
            sendPrePhaseData(unit);
        }
        refresh();
        return new Reply(202, Map.of("accepted", true));
    }

    private static String plainReport(String html) {
        var text = new StringBuilder();
        try {
            new ParserDelegator().parse(new StringReader(html), new HTMLEditorKit.ParserCallback() {
                @Override
                public void handleText(char[] data, int position) {
                    text.append(data);
                }

                @Override
                public void handleSimpleTag(HTML.Tag tag, MutableAttributeSet attributes, int position) {
                    if (tag == HTML.Tag.BR) {
                        text.append('\n');
                    }
                }

                @Override
                public void handleEndTag(HTML.Tag tag, int position) {
                    if (tag == HTML.Tag.P || tag == HTML.Tag.DIV) {
                        text.append('\n');
                    }
                }
            }, true);
        } catch (IOException impossible) {
            throw new java.io.UncheckedIOException(impossible);
        }
        return text.toString().replace('\u00a0', ' ').strip();
    }

    private static Reply error(int status, String message) {
        return new Reply(status, Map.of("error", message));
    }

    private record ArtRequest(long version, int width, int height, List<Hex> tiles) {}

    private static final class TerrainArt {
        private final HexTileset tileset;
        private long version = -1;
        private byte[] png;

        TerrainArt(megamek.common.game.Game game) {
            tileset = new HexTileset(game);
        }

        synchronized byte[] render(ArtRequest request) throws IOException {
            if (png != null && version == request.version()) return png;
            if (png == null) {
                tileset.loadFromFile(TilesetManager.FILENAME_DEFAULT_HEX_SET);
            }
            int hexWidth = HexTileset.HEX_W;
            int hexHeight = HexTileset.HEX_H;
            int stride = hexWidth * 3 / 4;
            int width = (request.width() - 1) * stride + hexWidth;
            int height = request.height() * hexHeight + hexHeight / 2;
            double scale = Math.min(1.0, 4096.0 / Math.max(width, height));
            var image = new java.awt.image.BufferedImage(Math.max(1, (int) Math.round(width * scale)),
                  Math.max(1, (int) Math.round(height * scale)), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var graphics = image.createGraphics();
            var images = new IdentityHashMap<java.awt.Image, java.awt.Image>();
            graphics.scale(scale, scale);
            graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                  java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            try {
                for (int x = 0; x < request.width(); x++) {
                    for (int y = 0; y < request.height(); y++) {
                        Hex hex = request.tiles().get(x * request.height() + y);
                        int left = x * stride;
                        int top = y * hexHeight + x % 2 * hexHeight / 2;
                        draw(graphics, images, tileset.getBase(hex), left, top);
                        for (var sprite : tileset.getSupers(hex)) draw(graphics, images, sprite, left, top);
                        for (var sprite : tileset.getOrthographic(hex)) draw(graphics, images, sprite, left, top);
                    }
                }
                drawElevationContours(graphics, request, stride, hexHeight);
            } finally {
                graphics.dispose();
                tileset.clearAllHexes();
            }
            var output = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(image, "png", output);
            png = output.toByteArray();
            version = request.version();
            return png;
        }

        private static void drawElevationContours(java.awt.Graphics2D graphics, ArtRequest request,
              int stride, int hexHeight) {
            // The native board draws contours between different surface or floor heights.
            int[] vertexX = {21, 62, 83, 62, 21, 0};
            int[] vertexY = {0, 0, 35, 71, 71, 35};
            graphics.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                  java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setStroke(new java.awt.BasicStroke(2));
            graphics.setColor(new java.awt.Color(20, 23, 18, 220));
            for (int x = 0; x < request.width(); x++) {
                for (int y = 0; y < request.height(); y++) {
                    var coords = new Coords(x, y);
                    int index = x * request.height() + y;
                    Hex hex = request.tiles().get(index);
                    int left = x * stride;
                    int top = y * hexHeight + x % 2 * hexHeight / 2;
                    for (int direction = 0; direction < 6; direction++) {
                        var neighbor = coords.translated(direction);
                        int nx = neighbor.getX();
                        int ny = neighbor.getY();
                        if (nx >= 0 && nx < request.width() && ny >= 0 && ny < request.height()) {
                            int adjacent = nx * request.height() + ny;
                            if (adjacent < index) continue;
                            Hex other = request.tiles().get(adjacent);
                            if (hex.getLevel() == other.getLevel() && hex.floor() == other.floor()) continue;
                        } else if (hex.getLevel() == 0) {
                            continue;
                        }
                        int next = (direction + 1) % 6;
                        graphics.drawLine(left + vertexX[direction], top + vertexY[direction],
                              left + vertexX[next], top + vertexY[next]);
                    }
                }
            }
        }

        private static void draw(java.awt.Graphics2D graphics, Map<java.awt.Image, java.awt.Image> images,
              java.awt.Image sprite, int x, int y) {
            if (sprite != null) {
                var loaded = images.computeIfAbsent(sprite, image -> new javax.swing.ImageIcon(image).getImage());
                graphics.drawImage(loaded, x, y, null);
            }
        }
    }

    private void boardArt(HttpExchange exchange) throws IOException {
        try (exchange) {
            var request = new ArtRequest[1];
            var renderer = new TerrainArt[1];
            try {
                SwingUtilities.invokeAndWait(() -> {
                    var board = terrainBoard;
                    if (board == null || board != getBoard() || snapshot == null || !isConnected()) return;
                    if (!Objects.equals(exchange.getRequestURI().getQuery(), "game=" + gameId + "&version=" + terrainVersion)) return;
                    if (terrainArt == null) terrainArt = new TerrainArt(getGame());
                    renderer[0] = terrainArt;
                    var tiles = new ArrayList<Hex>(board.getWidth() * board.getHeight());
                    for (int x = 0; x < board.getWidth(); x++) {
                        for (int y = 0; y < board.getHeight(); y++) {
                            tiles.add(board.getHex(x, y).duplicate());
                        }
                    }
                    request[0] = new ArtRequest(terrainVersion, board.getWidth(), board.getHeight(), tiles);
                });
                if (request[0] == null) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                byte[] png = renderer[0].render(request[0]);
                exchange.getResponseHeaders().set("Content-Type", "image/png");
                exchange.getResponseHeaders().set("Cache-Control", "private, no-store");
                exchange.sendResponseHeaders(200, png.length);
                exchange.getResponseBody().write(png);
            } catch (Exception failure) {
                failure.printStackTrace();
                exchange.sendResponseHeaders(500, -1);
            }
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        if ("GET".equals(exchange.getRequestMethod()) && "/api/board-art".equals(exchange.getRequestURI().getPath())) {
            boardArt(exchange);
            return;
        }
        try (exchange) {
            Reply[] reply = {error(500, "The gateway could not process the request.")};
            try {
                var route = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
                if (route.equals("GET /api/state")) {
                    SwingUtilities.invokeAndWait(() -> {
                        var state = state();
                        reply[0] = withComms(new Reply(state.status(), JSON.valueToTree(state.body())), exchange, null, this);
                    });
                } else if (route.equals("GET /api/weapons") || route.equals("GET /api/physical")) {
                    var query = exchange.getRequestURI().getQuery();
                    var matcher = java.util.regex.Pattern.compile("unit=(\\d{1,9})&target=(\\d{1,9})(?:&facing=([0-5]))?").matcher(query == null ? "" : query);
                    if (matcher.matches()) {
                        int unit = Integer.parseInt(matcher.group(1));
                        int target = Integer.parseInt(matcher.group(2));
                        SwingUtilities.invokeAndWait(() -> reply[0] = route.equals("GET /api/physical")
                              ? previewPhysical(unit, target, matcher.group(3) == null ? null : Integer.valueOf(matcher.group(3))) : preview(unit, target));
                    } else {
                        reply[0] = error(400, "Expected unit and target.");
                    }
                } else if ((route.equals("POST /api/moves") || route.equals("POST /api/moves/cancel") || route.equals("POST /api/vehicle-fire-preview") || route.equals("POST /api/fire") || route.equals("POST /api/ready")
                      || route.equals("POST /api/equipment") || route.equals("POST /api/strikes/tag") || route.equals("POST /api/strikes/spot") || route.equals("POST /api/strikes/predesignate") || route.equals("POST /api/strikes/minefield") || route.equals("POST /api/strikes/mine-clear") || route.equals("POST /api/strikes/asset-artillery") || route.equals("POST /api/asset-transport") || route.equals("POST /api/displace-vehicle") || route.equals("POST /api/popup") || route.equals("POST /api/strikes/strafing") || route.equals("POST /api/strikes/aerospace-decision") || route.equals("POST /api/strikes/air-cover") || route.equals("POST /api/strikes/air") || route.equals("POST /api/strikes/artillery") || route.equals("POST /api/weapon-modes") || route.equals("POST /api/physical") || route.equals("POST /api/move-preview") || route.equals("POST /api/decision") || route.equals("POST /api/reaction") || route.equals("POST /api/phase-pass") || route.equals("POST /api/deploy") || route.equals("POST /api/surrender"))
                      && "application/json".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Content-Type"))) {
                    var body = exchange.getRequestBody().readNBytes(4097);
                    if (body.length > 4096) {
                        reply[0] = error(413, "Command is too large.");
                    } else {
                        if (route.equals("POST /api/moves/cancel")) {
                            var order = JSON.readValue(body, CancelMove.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = cancelMove(order));
                        } else if (route.equals("POST /api/vehicle-fire-preview")) {
                            var request = JSON.readValue(body, VehiclePreview.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = previewVehicle(request));
                        } else if (route.equals("POST /api/strikes/tag")) {
                            var order = JSON.readValue(body, AssetTagOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitAssetTag(order));
                        } else if (route.equals("POST /api/strikes/spot")) {
                            var order = JSON.readValue(body, ArtillerySpotOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitArtillerySpot(order));
                        } else if (route.equals("POST /api/strikes/predesignate")) {
                            var order = JSON.readValue(body, ArtillerySetup.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = setupArtillery(order));
                        } else if (route.equals("POST /api/displace-vehicle")) {
                            var order = JSON.readValue(body, DisplacementOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = order == null || supportManager == null
                                  || !gameId.equals(order.gameId()) ? error(409, "Displacement is unavailable.")
                                  : supportManager.displaceVehicle(getLocalPlayerNumber(), order));
                        } else if (route.equals("POST /api/popup")) {
                            var order = JSON.readValue(body, PopupOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = order == null || supportManager == null
                                  || !gameId.equals(order.gameId()) ? error(409, "Popup controls are unavailable.")
                                  : supportManager.queuePopup(getLocalPlayerNumber(), order));
                        } else if (route.equals("POST /api/asset-transport")) {
                            var order = JSON.readValue(body, AssetTransportOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = order == null || supportManager == null
                                  || !gameId.equals(order.gameId()) ? error(409, "Asset transport is unavailable.")
                                  : supportManager.queueAssetTransport(getLocalPlayerNumber(), order));
                        } else if (route.equals("POST /api/strikes/asset-artillery")) {
                            var order = JSON.readValue(body, AssetArtilleryOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitAssetArtillery(order));
                        } else if (route.equals("POST /api/strikes/mine-clear")) {
                            var order = JSON.readValue(body, MineClearOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitMineClear(order));
                        } else if (route.equals("POST /api/strikes/minefield")) {
                            var order = JSON.readValue(body, MineOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitMine(order));
                        } else if (route.equals("POST /api/strikes/strafing")) {
                            var order = JSON.readValue(body, StrafeOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitStrafing(order));
                        } else if (route.equals("POST /api/strikes/aerospace-decision")) {
                            var order = JSON.readValue(body, AerospaceDecision.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitAerospaceDecision(order));
                        } else if (route.equals("POST /api/strikes/air-cover")) {
                            var order = JSON.readValue(body, AirCoverOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitAirCover(order));
                        } else if (route.equals("POST /api/strikes/air")) {
                            var order = JSON.readValue(body, AirOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitAir(order));
                        } else if (route.equals("POST /api/strikes/artillery")) {
                            var order = JSON.readValue(body, ArtilleryOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitArtillery(order));
                        } else if (route.equals("POST /api/equipment")) {
                            var request = JSON.readValue(body, EquipmentOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = configureEquipment(request));
                        } else if (route.equals("POST /api/weapon-modes")) {
                            var request = JSON.readValue(body, ModeOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = setWeaponModes(request));
                        } else if (route.equals("POST /api/ready")) {
                            var ready = JSON.readValue(body, Ready.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = acknowledgeReport(ready));
                        } else if (route.equals("POST /api/surrender")) {
                            var order = JSON.readValue(body, Surrender.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = surrender(order));
                        } else if (route.equals("POST /api/deploy")) {
                            var order = JSON.readValue(body, DeploymentOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitDeployment(order));
                        } else if (route.equals("POST /api/decision")) {
                            var order = JSON.readValue(body, DecisionOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = decide(order));
                        } else if (route.equals("POST /api/reaction")) {
                            var order = JSON.readValue(body, ReactionOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = react(order));
                        } else if (route.equals("POST /api/phase-pass")) {
                            var pass = JSON.readValue(body, PhasePass.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = passPhase(pass));
                        } else if (route.equals("POST /api/physical")) {
                            var order = JSON.readValue(body, PhysicalOrder.class);
                            SwingUtilities.invokeAndWait(() -> reply[0] = submitPhysical(order));
                        } else if (route.equals("POST /api/fire")) {
                            var shot = JSON.readValue(body, Shot.class);
                            reply[0] = error(400, "Expected a firing declaration.");
                            if (shot != null) {
                                SwingUtilities.invokeAndWait(() -> reply[0] = submitShot(shot));
                            }
                        } else {
                            var command = JSON.readValue(body, Command.class);
                            if (route.equals("POST /api/move-preview")) {
                                SwingUtilities.invokeAndWait(() -> reply[0] = previewMovement(command));
                            } else if (command == null) {
                                reply[0] = error(400, "Expected a move command.");
                            } else {
                                SwingUtilities.invokeAndWait(() -> reply[0] = submit(command));
                            }
                        }
                    }
                } else {
                    reply[0] = error(404, "Unknown endpoint.");
                }
            } catch (com.fasterxml.jackson.core.JsonProcessingException invalid) {
                reply[0] = error(400, "Invalid command JSON.");
            } catch (Exception exception) {
                exception.printStackTrace();
            }
            byte[] body = JSON.writeValueAsBytes(reply[0].body());
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(reply[0].status(), body.length);
            exchange.getResponseBody().write(body);
        }
    }

    private record CatalogUnit(int id, String name, String type, double tons, int bv, boolean deployable,
                               String techBase, int year, String era, boolean omni,
                               boolean supportAsset, boolean supportVeteran, boolean supportPlayable) {}
    private record SupportProfile(String grade, int target, int bsp, int bv) {}

    private static SupportProfile supportProfile(BattlefieldSupportAsset asset, boolean veteran) {
        return veteran ? new SupportProfile("Veteran", asset.getVeteranSkill(),
              asset.getVeteranBsp() + asset.tagSurchargeBsp(true), asset.getVeteranBv() + asset.tagSurchargeBv(true))
              : new SupportProfile("Regular", asset.getSkill(), asset.getBsp() + asset.tagSurchargeBsp(false),
                    asset.getBv() + asset.tagSurchargeBv(false));
    }
    private static String supportArtwork(Entity unit) {
        if (!(unit instanceof BattlefieldSupportAsset asset) || asset.getAssetType() != BFSAssetType.EMPLACEMENT) {
            return null;
        }
        String file = switch (asset.getShortName()) {
            case "Heavy Emplacement" -> "heavy-emplacement.png";
            case "Light Emplacement" -> "light-emplacement.png";
            case "MG Nest Emplacement" -> "mg-nest-emplacement.png";
            default -> null;
        };
        return file == null ? null : "/assets/battlefield-support/" + file;
    }

    private record SupportDetails(String name, String sprite, String movement, String range, String damage,
                                  int destroyCheck, int threshold, String specials, List<SupportProfile> profiles) {}
    private enum SupportGrade { REGULAR, VETERAN }
    private record Ejection(boolean automatic, boolean ammo, boolean engine, boolean torso, boolean head) {}

    private static Ejection ejection(Entity unit) {
        if (!(unit instanceof Mek mek) || !mek.hasEjectSeat()) return null;
        return new Ejection(mek.isAutoEject(), mek.isCondEjectAmmo(), mek.isCondEjectEngine(),
              mek.isCondEjectCTDest(), mek.isCondEjectHeadshot());
    }

    // The option instances belong to one freshly loaded roster entity. Only descriptors go over HTTP.
    private record Trait(String key, String group, String name, String description, String initial,
                         List<String> choices) {}
    private record TraitBinding(Trait view, IOption option) {}

    private static List<String> spaChoices(Entity entity, String key) {
        return switch (key) {
            case OptionsConstants.GUNNERY_WEAPON_SPECIALIST -> PilotSPAHelper.weaponSpecialistValidWeaponNames(entity, null);
            case OptionsConstants.GUNNERY_SANDBLASTER -> PilotSPAHelper.sandblasterValidWeaponNames(entity, null);
            case OptionsConstants.GUNNERY_SPECIALIST -> List.of(Crew.SPECIAL_ENERGY, Crew.SPECIAL_BALLISTIC, Crew.SPECIAL_MISSILE);
            case OptionsConstants.GUNNERY_RANGE_MASTER -> List.of(Crew.RANGEMASTER_MEDIUM, Crew.RANGEMASTER_LONG, Crew.RANGEMASTER_EXTREME);
            case OptionsConstants.MISC_HUMAN_TRO -> List.of(Crew.HUMAN_TRO_MEK, Crew.HUMAN_TRO_AERO, Crew.HUMAN_TRO_VEE, Crew.HUMAN_TRO_BA);
            case OptionsConstants.MISC_ENV_SPECIALIST -> List.of(Crew.ENVIRONMENT_SPECIALIST_FOG, Crew.ENVIRONMENT_SPECIALIST_LIGHT,
                  Crew.ENVIRONMENT_SPECIALIST_RAIN, Crew.ENVIRONMENT_SPECIALIST_SNOW, Crew.ENVIRONMENT_SPECIALIST_WIND);
            default -> List.of();
        };
    }

    private static void bindTrait(List<TraitBinding> result, String prefix, String group, IOption option, List<String> choices) {
        if (option.getName().equals(OptionsConstants.EDGE) && option.getType() == IOption.INTEGER) {
            result.add(new TraitBinding(new Trait(prefix + option.getName(), group, option.getDisplayableName(),
                  option.getDescription(), Integer.toString(option.intValue()), List.of()), option));
            return;
        }
        if (option.getType() == IOption.CHOICE && choices.isEmpty()) return;
        if (option.getType() != IOption.BOOLEAN && option.getType() != IOption.CHOICE && option.getType() != IOption.STRING) return;
        String description = option.getDescription();
        if (prefix.equals("spa:")) {
            var entry = megamek.common.options.SpaCatalog.getEntry(option.getName()).orElse(null);
            if (entry != null) {
                if (entry.isPlaceholder()) return;
                String missing = entry.getMissingText();
                description = entry.status().getDisplayableName() + " / CamOps p. " + entry.camOpsPage()
                      + " / Cost " + entry.costText() + " | " + description
                      + (missing == null ? "" : " | " + missing);
            }
        }
        String initial = option.getType() == IOption.BOOLEAN ? Boolean.toString(option.booleanValue())
              : option.booleanValue() ? option.stringValue() : "";
        if (option.getType() == IOption.STRING && !option.getName().equals(OptionsConstants.QUIRK_NEG_OBSOLETE)) {
            if (!option.getName().equals(OptionsConstants.QUIRK_POS_DIRECTIONAL_TORSO_MOUNT)
                  && !option.getName().equals(OptionsConstants.QUIRK_POS_DIRECTIONAL_TORSO_MOUNT_360)) return;
            var sets = new ArrayList<String>();
            for (String loc : List.of("HD", "LT", "RT", "CT")) {
                for (var previous : List.copyOf(sets)) sets.add(previous + " " + loc);
                sets.add(loc);
            }
            choices = sets;
            if (!initial.isEmpty() && !choices.contains(initial)) sets.add(initial);
        }
        result.add(new TraitBinding(new Trait(prefix + option.getName(), group, option.getDisplayableName(),
              description, initial, choices), option));
    }

    private static List<Mounted<?>> quirkMounts(Entity entity) {
        var mounts = new ArrayList<Mounted<?>>(entity.getWeaponList());
        for (var mount : entity.getMisc()) {
            if (mount.getType().hasFlag(MiscType.F_CLUB) || mount.getType().hasFlag(MiscType.F_SHIELD)) mounts.add(mount);
        }
        return mounts;
    }

    private static String mountLabel(Entity entity, Mounted<?> mount) {
        return mount.getName() + " / " + entity.getLocationAbbr(mount.getLocation()) + " #" + entity.getEquipmentNum(mount);
    }

    private static List<TraitBinding> traitBindings(Entity entity, boolean spas, boolean quirks) {
        var result = new ArrayList<TraitBinding>();
        if (entity instanceof BattlefieldSupportAsset) return result;
        if (spas && entity.getCrew() != null && !entity.isBuildingEntityOrGunEmplacement()) {
            var options = entity.getCrew().getOptions(PilotOptions.LVL3_ADVANTAGES);
            while (options.hasMoreElements()) {
                var option = options.nextElement();
                bindTrait(result, "spa:", "Pilot SPAs", option, spaChoices(entity, option.getName()));
            }
            for (String group : List.of(PilotOptions.EDGE_ADVANTAGES, PilotOptions.MD_ADVANTAGES, PilotOptions.EI_ADVANTAGES)) {
                var extras = entity.getCrew().getOptions(group);
                while (extras.hasMoreElements()) {
                    var option = extras.nextElement();
                    if (group.equals(PilotOptions.EDGE_ADVANTAGES)) {
                        bindTrait(result, "edge:", "Edge", option, List.of());
                    } else if (implantEligible(entity, option.getName())) {
                        bindTrait(result, "implant:", group.equals(PilotOptions.EI_ADVANTAGES)
                              ? "Enhanced imaging" : "Manei Domini", option, List.of());
                    }
                }
            }
        }
        if (!quirks) return result;
        for (var groups = entity.getQuirks().getGroups(); groups.hasMoreElements();) {
            var group = groups.nextElement();
            String label = Quirks.POS_QUIRKS.equals(group.getKey()) ? "Positive quirks" : "Negative quirks";
            for (var options = group.getOptions(); options.hasMoreElements();) {
                var option = options.nextElement();
                if (!Quirks.isQuirkDisallowed(option, entity)) bindTrait(result, "unit:", label, option, List.of());
            }
        }
        for (var mount : quirkMounts(entity)) {
            int id = entity.getEquipmentNum(mount);
            for (var groups = mount.getQuirks().getGroups(); groups.hasMoreElements();) {
                for (var options = groups.nextElement().getOptions(); options.hasMoreElements();) {
                    var option = options.nextElement();
                    if (!WeaponQuirks.isQuirkDisallowed(option, entity, mount.getType()))
                        bindTrait(result, "mount:" + id + ":", mountLabel(entity, mount), option, List.of());
                }
            }
        }
        return result;
    }

    // Same unit eligibility as Swing PilotOptionsPanel.
    private static boolean implantEligible(Entity entity, String key) {
        return switch (key) {
            case OptionsConstants.MD_VDNI, OptionsConstants.MD_BVDNI -> !entity.isConventionalInfantry();
            case OptionsConstants.MD_PL_ENHANCED, OptionsConstants.MD_PL_I_ENHANCED, OptionsConstants.MD_PL_MASC,
                 OptionsConstants.MD_CYBER_IMP_AUDIO, OptionsConstants.MD_CYBER_IMP_VISUAL,
                 OptionsConstants.MD_CYBER_IMP_LASER, OptionsConstants.MD_CYBER_IMP_TELE,
                 OptionsConstants.MD_GAS_EFFUSER_PHEROMONE, OptionsConstants.MD_GAS_EFFUSER_TOXIN -> entity.isConventionalInfantry();
            default -> true;
        };
    }

    private static void applyTraits(Entity entity, Map<String,String> changes) {
        if (changes == null || changes.isEmpty()) return;
        var remaining = new HashMap<>(changes);
        for (var binding : traitBindings(entity, true, true)) {
            var view = binding.view();
            if (!remaining.containsKey(view.key())) continue;
            String value = remaining.remove(view.key());
            if (value == null) throw new IllegalArgumentException("Missing value for " + view.name());
            if (binding.option().getType() == IOption.INTEGER) {
                if (!value.matches("[0-9]+")) throw new IllegalArgumentException("Enter a nonnegative Edge value.");
                binding.option().setValue(Integer.parseInt(value));
            } else if (binding.option().getType() == IOption.BOOLEAN) {
                if (!value.equals("true") && !value.equals("false")) throw new IllegalArgumentException("Choose on or off for " + view.name());
                binding.option().setValue(Boolean.parseBoolean(value));
            } else if (binding.option().getType() == IOption.CHOICE) {
                if (!value.isEmpty() && !view.choices().contains(value)) throw new IllegalArgumentException("Invalid choice for " + view.name());
                binding.option().setValue(value.isEmpty() ? "None" : value);
            } else if (binding.option().getName().equals(OptionsConstants.QUIRK_NEG_OBSOLETE)) {
                if (!value.isEmpty() && !value.matches("[0-9]{4}(,[0-9]{4}){0,15}"))
                    throw new IllegalArgumentException("Enter obsolete and reintroduction years separated by commas.");
                binding.option().setValue(value);
            } else {
                if (!value.isEmpty() && !view.choices().contains(value))
                    throw new IllegalArgumentException("Choose valid directional mount locations.");
                binding.option().setValue(value);
            }
        }
        if (!remaining.isEmpty()) throw new IllegalArgumentException("Unknown or ineligible SPA or quirk for this unit.");
    }

    private static List<String> activeTraits(Entity unit) {
        var result = new ArrayList<String>();
        var rules = unit.getGame().getOptions();
        if (rules.booleanOption(OptionsConstants.RPG_PILOT_ADVANTAGES)) {
            var options = unit.getCrew().getOptions(PilotOptions.LVL3_ADVANTAGES);
            while (options.hasMoreElements()) {
                var option = options.nextElement();
                if (option.booleanValue()) result.add("SPA / " + option.getDisplayableNameWithValue());
            }
        }
        if (rules.booleanOption(OptionsConstants.EDGE)) {
            result.add("Edge / " + unit.getCrew().getOptions().intOption(OptionsConstants.EDGE) + " remaining");
        }
        if (megamek.common.enums.NeuralInterfaceMode.from(rules).allowsImplants()) {
            for (var group : List.of(PilotOptions.MD_ADVANTAGES, PilotOptions.EI_ADVANTAGES)) {
                var options = unit.getCrew().getOptions(group);
                while (options.hasMoreElements()) {
                    var option = options.nextElement();
                    if (option.booleanValue()) result.add("Implant / " + option.getDisplayableName());
                }
            }
        }
        if (rules.booleanOption(OptionsConstants.ADVANCED_STRATOPS_QUIRKS)) {
            for (var option : unit.getQuirks().activeQuirks()) result.add("Quirk / " + option.getDisplayableNameWithValue());
            for (var mount : quirkMounts(unit)) {
                for (var option : mount.getQuirks().activeQuirks())
                    result.add(mountLabel(unit, mount) + " / " + option.getDisplayableNameWithValue());
            }
        }
        return result;
    }

    private record RosterUnit(int id, int piloting, int gunnery, SupportGrade supportGrade, Integer startMode, int deployRound, boolean hidden, int network, Integer master, Integer altitude, Integer velocity, Ejection ejection, Map<String,String> traits, Paint paint) {}
    private record Form(int id, String name) {}
    private record Conversion(String current, List<Form> forms) {}

    private static List<Form> startingForms(Entity unit) {
        if (unit instanceof QuadVee) return List.of(new Form(QuadVee.CONV_MODE_MEK, "Quad"),
              new Form(QuadVee.CONV_MODE_VEHICLE, "Vehicle"));
        if (!(unit instanceof LandAirMek lam)) return List.of();
        var forms = new ArrayList<Form>();
        forms.add(new Form(LandAirMek.CONV_MODE_MEK, "Mek"));
        if (lam.getLAMType() != LandAirMek.LAM_BIMODAL) forms.add(new Form(LandAirMek.CONV_MODE_AIR_MEK, "AirMek"));
        forms.add(new Form(LandAirMek.CONV_MODE_FIGHTER, "Fighter"));
        return forms;
    }

    private static Conversion conversion(Entity unit, boolean active) {
        var all = startingForms(unit);
        if (all.isEmpty()) return null;
        String current = all.stream().filter(form -> form.id() == unit.getConversionMode()).map(Form::name)
              .findFirst().orElse(unit.getMovementMode().toString());
        if (!active || unit.isProne() || unit.isImmobile() || unit.getElevation() < 0
              || unit instanceof QuadVee vehicle && vehicle.conversionCost() > unit.getRunMP()) {
            return new Conversion(current, List.of());
        }
        return new Conversion(current, all.stream().filter(form -> form.id() != unit.getConversionMode()
              && (!(unit instanceof LandAirMek lam) || lam.canConvertTo(lam.getConversionMode(), form.id()))).toList());
    }
    private record SupportQuoteOrder(List<RosterUnit> units, Integer bvLimit, Integer bspLimit,
                                     List<SupportStrikeCard> strikes, boolean hiddenAerospace) {}
    private record SupportQuoteLine(int bv, SupportProfile support) {}
    private record SupportQuote(List<SupportQuoteLine> units, List<StrikePrice> strikes, int bv, int bsp, boolean overBudget) {}
    private record SheetOrientation(boolean horizontal, boolean vertical) {}
    // Each selected board is subdivided into standard sheet equivalents for private predesignations.
    private record SheetGrid(int columns, int rows, int width, int height) {
        static SheetGrid of(Board board, BoardLayout layout) {
            int cols = layout == null ? 1 : layout.columns(), rows = layout == null ? 1 : layout.rows();
            return new SheetGrid(cols * Math.max(1, Math.round(board.getWidth() / (15f * cols))),
                  rows * Math.max(1, Math.round(board.getHeight() / (17f * rows))), board.getWidth(), board.getHeight());
        }
        int quota() { return 5 + 3 * Math.max(0, (columns * rows - 4) / 2); }
        int sheet(PathHex cell) { return (cell.y() * rows / height) * columns + cell.x() * columns / width; }
        void validate(Board board, List<SupportStrikeCard> strikes) {
            long needed = strikes.stream().filter(card -> card.isHostedArtillery() && card.copperheadGroups() == 0).count() * quota();
            if (needed == 0) return;
            int[] capacity = new int[columns * rows];
            for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) {
                if (board.getHex(x, y) != null) {
                    int index = sheet(new PathHex(x, y));
                    if (capacity[index] < 5) { capacity[index]++; if (--needed == 0) return; }
                }
            }
            throw new IllegalArgumentException("Not enough map sheets for these artillery predesignations (five per sheet).");
        }
    }

    private record BoardLayout(int columns, int rows, List<String> boards, List<SheetOrientation> orientations) {
        static BoardLayout of(String map, BoardLayout layout) {
            if (layout == null && map != null) layout = new BoardLayout(1, 1, List.of(map), null);
            if (layout == null || layout.columns < 1 || layout.columns > 3 || layout.rows < 1 || layout.rows > 3
                  || layout.boards == null || layout.boards.size() != layout.columns * layout.rows
                  || layout.boards.stream().anyMatch(id -> id == null || id.isBlank())) {
                throw new IllegalArgumentException("Choose a board for every position in a layout up to 3 by 3.");
            }
            var orientations = layout.orientations;
            if (orientations == null) {
                orientations = Collections.nCopies(layout.boards.size(), new SheetOrientation(false, false));
            } else if (orientations.size() != layout.boards.size() || orientations.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Choose an orientation for each sheet.");
            }
            return new BoardLayout(layout.columns, layout.rows, List.copyOf(layout.boards), List.copyOf(orientations));
        }
    }
    private enum OptionalRule {
        SPRINT(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_SPRINT),
        VEHICLE_MANEUVERS(OptionsConstants.ADVANCED_GROUND_MOVEMENT_VEHICLE_ADVANCED_MANEUVERS),
        CAREFUL_STAND(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_CAREFUL_STAND),
        BULLDOZER(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_BULLDOZER),
        BACKHOE(OptionsConstants.UNOFFICIAL_BACKHOE_CLEARS_RUBBLE),
        PILOT_SPAS(OptionsConstants.RPG_PILOT_ADVANTAGES),
        EDGE(OptionsConstants.EDGE),
        IMPLANTS(OptionsConstants.ADVANCED_NEURAL_INTERFACE_MODE),
        TRACK_IMPLANTS(OptionsConstants.ADVANCED_NEURAL_INTERFACE_MODE),
        QUIRKS(OptionsConstants.ADVANCED_STRATOPS_QUIRKS),
        HIDDEN(OptionsConstants.ADVANCED_HIDDEN_UNITS),
        CONDITIONAL_EJECTION(OptionsConstants.RPG_CONDITIONAL_EJECTION),
        CAPITAL_FIGHTERS(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER),
        ON_MAP_PREDESIGNATE(OptionsConstants.ADVANCED_COMBAT_ON_MAP_PREDESIGNATE),
        SCAN_MISSION(OptionsConstants.VICTORY_USE_SENSOR_CHECK),
        TAC_SCAN(OptionsConstants.ADVANCED_TAC_OPS_SCANNING),
        GHOST_TARGETS(OptionsConstants.ADVANCED_TAC_OPS_GHOST_TARGET),
        ECCM(OptionsConstants.ADVANCED_TAC_OPS_ECCM),
        TRIP(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_TRIP_ATTACK),
        GRAPPLE(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_GRAPPLING),
        RETRACTABLE_BLADES(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_RETRACTABLE_BLADES),
        CLUBS_PUNCH(OptionsConstants.ADVANCED_COMBAT_CLUBS_PUNCH),
        JUMP_JET(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_JUMP_JET_ATTACK),
        ABANDON(OptionsConstants.ADVANCED_GROUND_MOVEMENT_VEHICLES_CAN_EJECT),
        HULL_DOWN(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_HULL_DOWN),
        EVADE(OptionsConstants.ADVANCED_GROUND_MOVEMENT_TAC_OPS_EVADE),
        DIG_IN(OptionsConstants.ADVANCED_TAC_OPS_DIG_IN),
        TAKE_COVER(OptionsConstants.ADVANCED_TAC_OPS_TAKE_COVER);
        final String option;
        OptionalRule(String option) { this.option = option; }
    }

    private static void applyOptionalRules(megamek.common.game.Game game, Set<OptionalRule> rules) {
        if (rules == null) return;
        if (rules.contains(OptionalRule.SCAN_MISSION)) game.getOptions().getOption(OptionsConstants.VICTORY_USE_OBJECTIVES).setValue(true);
        for (var rule : rules) if (rule != null && rule != OptionalRule.IMPLANTS && rule != OptionalRule.TRACK_IMPLANTS)
            game.getOptions().getOption(rule.option).setValue(true);
        if (rules.contains(OptionalRule.IMPLANTS) || rules.contains(OptionalRule.TRACK_IMPLANTS)) {
            game.getOptions().getOption(OptionsConstants.ADVANCED_NEURAL_INTERFACE_MODE).setValue(
                  rules.contains(OptionalRule.TRACK_IMPLANTS) ? OptionsConstants.NEURAL_INTERFACE_MODE_FULL_TRACKING
                        : OptionsConstants.NEURAL_INTERFACE_MODE_PILOT_ONLY);
        }
    }

    private record VictoryRules(int rounds, int destroyed, int ratio, int kills, boolean commanders, int required) {
        VictoryRules {
            int count = (destroyed > 0 ? 1 : 0) + (ratio > 0 ? 1 : 0) + (kills > 0 ? 1 : 0) + (commanders ? 1 : 0);
            if (rounds < 0 || destroyed < 0 || destroyed > 100 || ratio < 0 || kills < 0
                  || required < 1 || required > Math.max(1, count)) {
                throw new IllegalArgumentException("Choose a valid victory threshold and number of conditions.");
            }
        }
        void apply(megamek.common.game.Game game) {
            var options = game.getOptions();
            options.getOption(OptionsConstants.VICTORY_CHECK_VICTORY).setValue(true);
            options.getOption(OptionsConstants.VICTORY_ACHIEVE_CONDITIONS).setValue(required);
            options.getOption(OptionsConstants.VICTORY_COMMANDER_KILLED).setValue(commanders);
            if (rounds > 0) {
                options.getOption(OptionsConstants.VICTORY_USE_GAME_TURN_LIMIT).setValue(true);
                options.getOption(OptionsConstants.VICTORY_GAME_TURN_LIMIT).setValue(rounds);
            }
            if (destroyed > 0) {
                options.getOption(OptionsConstants.VICTORY_USE_BV_DESTROYED).setValue(true);
                options.getOption(OptionsConstants.VICTORY_BV_DESTROYED_PERCENT).setValue(destroyed);
            }
            if (ratio > 0) {
                options.getOption(OptionsConstants.VICTORY_USE_BV_RATIO).setValue(true);
                options.getOption(OptionsConstants.VICTORY_BV_RATIO_PERCENT).setValue(ratio);
            }
            if (kills > 0) {
                options.getOption(OptionsConstants.VICTORY_USE_KILL_COUNT).setValue(true);
                options.getOption(OptionsConstants.VICTORY_GAME_KILL_COUNT).setValue(kills);
            }
        }
    }

    private record Environment(Light light, Weather weather, Atmosphere atmosphere, Wind wind,
                               WindDirection direction, Fog fog, int temperature, float gravity) {
        Environment {
            if (light == null || weather == null || atmosphere == null || wind == null || direction == null || fog == null
                  || temperature < -200 || temperature > 200 || !Float.isFinite(gravity) || gravity < 0.1f || gravity > 10) {
                throw new IllegalArgumentException("Choose complete conditions, -200 to 200 C and 0.1 to 10 G.");
            }
        }
        void apply(megamek.common.game.Game game) {
            var conditions = new PlanetaryConditions();
            boolean noWeather = atmosphere == Atmosphere.VACUUM || atmosphere == Atmosphere.TRACE || atmosphere == Atmosphere.THIN;
            conditions.setAtmosphere(atmosphere);
            conditions.setLight(light);
            conditions.setWeather(noWeather ? Weather.CLEAR : weather);
            conditions.setFog(noWeather ? Fog.FOG_NONE : fog);
            conditions.setWind(atmosphere == Atmosphere.VACUUM ? Wind.CALM : wind);
            conditions.setWindDirection(direction);
            conditions.setTemperature(temperature);
            conditions.setGravity(gravity);
            game.setPlanetaryConditions(conditions);
        }
    }

    private static String describeConditions(PlanetaryConditions c) {
        return c.getLight() + " | " + c.getWeather() + " | " + c.getFog() + " | " + c.getWind()
              + (c.getWind() == Wind.CALM ? "" : " " + c.getWindDirection()) + " | " + c.getAtmosphere()
              + " | " + c.getTemperature() + " C | " + c.getGravity() + " G";
    }

    private record SetupOrder(String map, List<RosterUnit> units, Integer bvLimit, BoardLayout layout,
                              boolean totalWarfare, Integer battlefieldSupportVersion, Integer bspLimit, List<SupportStrikeCard> strikes, BotOptions bot, OpFor opfor, boolean calledShots, Set<OptionalRule> optionalRules, Environment environment, VictoryRules victoryRules) {}
    record RolledMek(Entity unit, int catalogId) {}
    record OpFor(String table, String faction, int year, int count) {}
    private record ServerConnection(String host, int port, String name) {}
    private enum MatchScenario {
        SKIRMISH("Skirmish", Board.START_S, Board.START_N, 0),
        CORNERS("Corner engagement", Board.START_SW, Board.START_NE, 0),
        TIMED("Eight-round engagement", Board.START_S, Board.START_N, 8),
        FORTIFIED("Fortified defense (Team 2 defends)", Board.START_S, Board.START_N, 0);

        final String label;
        final int firstEdge;
        final int secondEdge;
        final int roundLimit;

        MatchScenario(String label, int firstEdge, int secondEdge, int roundLimit) {
            this.label = label;
            this.firstEdge = firstEdge;
            this.secondEdge = secondEdge;
            this.roundLimit = roundLimit;
        }
    }

    private record HostOrder(String name, String map, Integer bvLimit, boolean doubleBlind, BoardLayout layout,
                             boolean tacticalSensors, MatchScenario scenario, Integer playerCount, boolean asyncReports,
                             Boolean totalWarfare, Integer battlefieldSupportVersion, Integer bspLimit, boolean calledShots, Set<OptionalRule> optionalRules, Environment environment, VictoryRules victoryRules) {
        boolean usesTotalWarfare() {
            // Rooms saved before this preference was introduced were hosted under Total Warfare.
            return totalWarfare == null || totalWarfare;
        }
    }
    private record JoinOrder(String code, String name) {}
    private record ReadyOrder(List<RosterUnit> units, List<SupportStrikeCard> strikes) {}
    private record TeamOrder(int seat, int team, Integer zone) {}
    private enum CommsChannel { ALL, TEAM, ENEMY, INDIVIDUAL, SERVER }
    private record CommsOrder(String session, CommsChannel channel, Integer recipient, String text) {}
    private record CommsMessage(long sequence, CommsChannel channel, String sender, String destination, String text) {}
    private record CommsPlayer(int id, String name, int team) {}
    private record CommsView(String session, boolean server, Integer self, Integer team,
                             List<CommsPlayer> players, List<CommsMessage> messages) {}

    private static final class CommsInbox {
        final String session = UUID.randomUUID().toString();
        private final Deque<CommsMessage> messages = new ArrayDeque<>();
        private long sequence;
        private long nextSend;

        synchronized boolean canSend() {
            long now = System.nanoTime();
            if (nextSend != 0 && now - nextSend < 0) return false;
            nextSend = now + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(400);
            return true;
        }

        synchronized void add(CommsChannel channel, String sender, String destination, String text) {
            if (messages.size() == 100) messages.removeFirst();
            messages.addLast(new CommsMessage(++sequence, channel, sender, destination, text));
        }

        synchronized List<CommsMessage> since(long cursor) {
            return messages.stream().filter(message -> message.sequence() > cursor).toList();
        }
    }

    private static Reply withComms(Reply reply, HttpExchange exchange, Seat seat, LiveGateway client) {
        if (reply.status() != 200 || (seat == null && (client == null || client.remoteAddress == null))) return reply;
        var inbox = seat == null ? client.comms : seat.comms;
        var query = Objects.requireNonNullElse(exchange.getRequestURI().getRawQuery(), "");
        var cursor = java.util.regex.Pattern.compile("comms=([a-f0-9-]{36}):(\\d{1,16})").matcher(query);
        long after = cursor.matches() && inbox.session.equals(cursor.group(1)) ? Long.parseLong(cursor.group(2)) : 0;
        var players = seat == null ? List.<CommsPlayer>of() : seat.room.players.stream()
              .map(player -> new CommsPlayer(player.id, player.name, player.team)).toList();
        var view = new CommsView(inbox.session, client != null && client.isConnected(),
              seat == null ? null : seat.id, seat == null ? null : seat.team, players, inbox.since(after));
        com.fasterxml.jackson.databind.node.ObjectNode body = JSON.valueToTree(reply.body());
        body.set("comms", JSON.valueToTree(view));
        return new Reply(200, body);
    }

    private static Reply sendComms(HttpExchange exchange, Seat seat, LiveGateway client) throws Exception {
        if (!exchange.getRequestMethod().equals("POST")) return error(405, "Use POST for Comms.");
        if (seat == null && (client == null || client.remoteAddress == null)) return error(401, "Join a match or connect to a server.");
        if (!"application/json".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Content-Type"))) {
            return error(415, "Expected application/json.");
        }
        var bytes = exchange.getRequestBody().readNBytes(8193);
        if (bytes.length > 8192) return error(413, "Message is too large.");
        var order = JSON.readValue(bytes, CommsOrder.class);
        var inbox = seat == null ? client.comms : seat.comms;
        if (order == null || !inbox.session.equals(order.session())) return error(409, "This Comms session has changed.");
        var text = order.text() == null ? "" : order.text().strip();
        if (order.channel() == null || text.isEmpty() || text.length() > 500 || text.chars().anyMatch(Character::isISOControl)) {
            return error(400, "Enter a single-line message of up to 500 characters.");
        }
        if (order.channel() == CommsChannel.SERVER) {
            if (client == null || !client.isConnected()) return error(409, "The MegaMek server is unavailable.");
            if (!inbox.canSend()) return error(429, "Wait a moment before sending again.");
            SwingUtilities.invokeAndWait(() -> client.sendChat(text));
            return new Reply(202, Map.of("accepted", true));
        }
        if (seat == null) return error(400, "Match channels are available in hosted matches.");
        synchronized (seat.room) {
            var players = seat.room.players;
            if (!players.contains(seat)) return error(401, "Join a match first.");
            var channel = order.channel();
            var target = order.recipient();
            var recipients = players.stream().filter(player -> switch (channel) {
                case ALL -> true;
                case TEAM -> player.team == seat.team;
                case ENEMY -> player.team != seat.team && Objects.equals(player.team, target);
                case INDIVIDUAL -> player != seat && Objects.equals(player.id, target);
                case SERVER -> false;
            }).toList();
            if (recipients.isEmpty()) return error(400, "Choose an available recipient.");
            if (!inbox.canSend()) return error(429, "Wait a moment before sending again.");
            String destination = switch (channel) {
                case ALL -> "All";
                case TEAM -> "Team " + seat.team;
                case ENEMY -> "Team " + target;
                case INDIVIDUAL -> recipients.getFirst().name;
                case SERVER -> "";
            };
            for (var recipient : recipients) recipient.comms.add(channel, seat.name, destination, text);
            if (!recipients.contains(seat)) inbox.add(channel, seat.name, destination, text);
        }
        return new Reply(202, Map.of("accepted", true));
    }

    private record SavedSeat(String token, String name, int id, int team, List<RosterUnit> roster, int strafingPurchases, SupportStrikeCard minefield, List<SupportStrikeCard> aerospace, List<SupportStrikeCard> additionalMines, Integer zone) {}
    private record SavedRoom(String code, HostOrder settings, List<SavedSeat> players) {}

    private static final class Seat {
        final String token;
        final String name;
        final int id;
        final Room room;
        final CommsInbox comms = new CommsInbox();
        volatile int team;
        volatile Integer zone;
        volatile List<RosterUnit> roster;
        volatile int strafingPurchases;
        volatile SupportStrikeCard minefield;
        volatile List<SupportStrikeCard> additionalMines;
        volatile List<SupportStrikeCard> aerospace;
        volatile LiveGateway client;
        volatile MatchOutcome recoveredOutcome;

        Seat(SavedSeat saved, Room room) {
            token = saved.token();
            name = saved.name();
            id = saved.id();
            team = saved.team();
            zone = saved.zone();
            roster = saved.roster();
            strafingPurchases = saved.strafingPurchases();
            minefield = saved.minefield();
            additionalMines = Objects.requireNonNullElse(saved.additionalMines(), List.of());
            aerospace = Objects.requireNonNullElse(saved.aerospace(), List.of());
            this.room = room;
        }

        SavedSeat saved() {
            return new SavedSeat(token, name, id, team, roster, strafingPurchases, minefield, aerospace, additionalMines, zone);
        }
    }

    private static final class Room {
        final String code;
        final HostOrder settings;
        final Seat host;
        volatile Board board;
        final List<Seat> players = new java.util.concurrent.CopyOnWriteArrayList<>();
        volatile Server server;
        volatile boolean starting;
        volatile boolean recovered;
        volatile String error;

        Room(SavedRoom saved, Board board) {
            code = saved.code();
            settings = saved.settings();
            this.board = board;
            saved.players().forEach(player -> players.add(new Seat(player, this)));
            host = players.getFirst();
        }

        String saveName() {
            return "ttc-" + code;
        }

        Path savePath() {
            return Path.of(megamek.MMConstants.SAVEGAME_DIR, saveName() + megamek.MMConstants.SAVE_FILE_GZ_EXT);
        }
    }
    private static final String GRASSLANDS = "Grasslands BattleMats/32x17 Grasslands A BattleMat";

    private record BoardChoice(String id, int width, int height, String format) {}

    private static String boardFormat(String id, int width, int height) {
        if ((long) width * height >= 64 * 34 || Arrays.stream(id.split("[^A-Za-z0-9]+")).anyMatch("BFM"::equalsIgnoreCase)) {
            return "Large format";
        }
        String folder = id.split("/", 2)[0].toLowerCase(Locale.ROOT);
        if (folder.contains("battlemat")) return "BattleMats";
        if (folder.startsWith("map set ") || folder.startsWith("map pack ")
              || Set.of("agoac maps", "beginner box", "clan invasion boxset", "clan invasion reinforcement box",
                    "essentials box maps", "battle of tukayyid pack").contains(folder)) return "Paper map sheets";
        return "Other boards";
    }

    private static List<MapHex> mapTerrain(Board board) {
        var tiles = new ArrayList<MapHex>();
        for (int x = 0; x < board.getWidth(); x++) {
            for (int y = 0; y < board.getHeight(); y++) {
                var hex = board.getHex(x, y);
                String surface = board.isSpace() ? "space" : hex.containsTerrain(Terrains.BUILDING) || hex.containsTerrain(Terrains.FUEL_TANK)
                      ? "building" : hex.containsTerrain(Terrains.ICE) || hex.containsTerrain(Terrains.SNOW) ? "ice"
                      : hex.containsTerrain(Terrains.WATER) ? "water"
                      : hex.containsTerrain(Terrains.WOODS) ? "woods"
                      : hex.containsTerrain(Terrains.JUNGLE) || hex.containsTerrain(Terrains.SWAMP) ? "vegetation"
                      : hex.containsTerrain(Terrains.ROAD) || hex.containsTerrain(Terrains.PAVEMENT) ? "road"
                      : hex.containsTerrain(Terrains.MAGMA) ? "magma"
                      : hex.containsTerrain(Terrains.ROUGH) || hex.containsTerrain(Terrains.RUBBLE) ? "rough" : "clear";
                int woods = hex.containsTerrain(Terrains.WOODS) ? hex.terrainLevel(Terrains.WOODS) : 0;
                tiles.add(new MapHex(surface, hex.getLevel(), woods, Math.max(0, hex.terrainLevel(Terrains.SMOKE))));
            }
        }
        return List.copyOf(tiles);
    }

    private static final class BoardCatalog {
        private record Entry(BoardChoice choice, Path path) {}
        static final String SPACE = "Space / 32x34 Open space";

        private final Map<String, Entry> boards = new TreeMap<>();
        private BoardLayout previewedLayout;
        private Board previewedBoard;

        BoardCatalog() throws IOException {
            var root = Configuration.boardsDir();
            scan(root.toPath());
            scan(new File(Configuration.userDataDir(), root.toString()).toPath());
            boards.put(SPACE, new Entry(new BoardChoice(SPACE, 32, 34, "Space"), null));
        }

        private void scan(Path root) throws IOException {
            if (!Files.isDirectory(root)) return;
            try (var paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile)
                      .filter(path -> path.getFileName().toString().endsWith(".board"))
                      .forEach(path -> {
                          String relative = root.relativize(path).toString().replace(File.separatorChar, '/');
                          String id = relative.substring(0, relative.length() - ".board".length());
                          try {
                              var size = Board.getSize(path.toFile());
                              if (size == null) boards.remove(id);
                              else boards.put(id, new Entry(new BoardChoice(id, size.width(), size.height(), boardFormat(id, size.width(), size.height())), path));
                          } catch (IllegalArgumentException invalidSize) {
                              boards.remove(id);
                          }
                      });
            }
        }

        List<BoardChoice> choices() {
            return boards.values().stream().map(Entry::choice).toList();
        }

        static String label(String id) {
            return "flat".equals(id) ? "Flat test board" : boardId(id);
        }

        Board load(String id) throws IOException {
            if (SPACE.equals(id)) return Board.getSpaceBoard(32, 34);
            if ("flat".equals(id)) return fixtureBoard(false);
            var entry = boards.get(boardId(id));
            if (entry == null || !Files.isRegularFile(entry.path())) {
                throw new IllegalArgumentException("Choose an available server board.");
            }
            var board = new Board();
            board.load(entry.path().toFile());
            if (board.getWidth() != entry.choice().width() || board.getHeight() != entry.choice().height()) {
                throw new IOException("Could not load the selected board. Restart the gateway to refresh its board list.");
            }
            return board;
        }

        private static void orientSheet(Board sheet, SheetOrientation orientation) {
            boolean horizontal = orientation.horizontal();
            boolean vertical = orientation.vertical();
            if (!horizontal && !vertical) return;
            int width = sheet.getWidth();
            int height = sheet.getHeight();
            var mirrored = new Hex[width * height];
            int[] directional = { Terrains.ROAD, Terrains.BUILDING, Terrains.FUEL_TANK, Terrains.BRIDGE };
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    var hex = sheet.getHex(x, y).duplicate();
                    for (int type : directional) {
                        var terrain = hex.getTerrain(type);
                        if (terrain == null || !terrain.hasExitsSpecified()) continue;
                        int exits = terrain.getExits();
                        terrain.flipExits(horizontal, vertical);
                        // A left-right mirror leaves the north and south directions unchanged.
                        if (!vertical) terrain.setExits(terrain.getExits() | (exits & 0x09));
                    }
                    int targetX = horizontal ? width - 1 - x : x;
                    int targetY = vertical ? height - 1 - y : y;
                    mirrored[targetY * width + targetX] = hex;
                }
            }
            sheet.newData(width, height, mirrored, null);
        }

        private Board assemble(BoardLayout layout) throws IOException {
            var sheets = new Board[layout.boards.size()];
            for (int i = 0; i < sheets.length; i++) {
                var sheet = load(layout.boards.get(i));
                if (sheet.isSpace() && sheets.length == 1) return sheet;
                if (!sheet.isGround()) throw new IllegalArgumentException("Choose a single space board or a ground layout.");
                if (i > 0 && (sheet.getWidth() != sheets[0].getWidth() || sheet.getHeight() != sheets[0].getHeight())) {
                    throw new IllegalArgumentException("Every board in the layout must have the same size.");
                }
                orientSheet(sheet, layout.orientations.get(i));
                sheets[i] = sheet;
            }
            if (sheets.length == 1) return sheets[0];
            return BoardUtilities.combine(sheets[0].getWidth(), sheets[0].getHeight(),
                  layout.columns, layout.rows, sheets, MapSettings.MEDIUM_GROUND);
        }

        synchronized Map<String, Object> preview(BoardLayout layout) throws IOException {
            if (!layout.equals(previewedLayout)) {
                previewedBoard = assemble(layout);
                previewedLayout = layout;
            }
            return describeLayout(layout, previewedBoard);
        }

        synchronized Board takeLayout(BoardLayout layout) throws IOException {
            if (!layout.equals(previewedLayout)) return assemble(layout);
            // MegaMek can generate terrain along odd-width seams. Reuse the previewed board.
            var board = previewedBoard;
            previewedBoard = null;
            previewedLayout = null;
            return board;
        }

        static String label(BoardLayout layout) {
            return layout.boards.size() == 1 ? label(layout.boards.getFirst())
                  : layout.columns + " x " + layout.rows + " board layout";
        }

        Map<String, Object> describeLayout(BoardLayout layout, Board board) {
            int sheetWidth = board.getWidth() / layout.columns;
            return Map.of("name", label(layout), "width", board.getWidth(), "height", board.getHeight(),
                  "columns", layout.columns, "rows", layout.rows, "sheetWidth", sheetWidth,
                  "terrain", mapTerrain(board), "ground", board.isGround());
        }

        private static String boardId(String id) {
            return "grasslands".equals(id) ? GRASSLANDS : id;
        }
    }

    // Persist stable native names, never client-supplied filesystem paths or catalog indices.
    private record Paint(String key, int angle, int scale) {
        Camouflage camouflage() {
            if (key == null || angle < -180 || angle > 180 || scale < 1 || scale > 30) {
                throw new IllegalArgumentException("Invalid paint settings.");
            }
            if (PaintLibrary.colors.containsKey(key)) return Camouflage.of(PlayerColour.valueOf(key));
            if (!PaintLibrary.patterns.containsKey(key)) throw new IllegalArgumentException("Unknown camouflage.");
            int split = key.lastIndexOf('/') + 1;
            var result = new Camouflage(key.substring(0, split), key.substring(split));
            result.setRotationAngle(angle);
            result.setScale(scale);
            return result;
        }
    }

    private static final class PaintLibrary {
        static final Map<String,String> colors = new LinkedHashMap<>();
        static final Map<String,Path> patterns = new LinkedHashMap<>();
        static {
            for (var color : PlayerColour.values()) colors.put(color.name(), "#%06x".formatted(color.getHex()));
            var root = Configuration.camoDir().toPath();
            if (Files.isDirectory(root)) try (var files = Files.walk(root)) {
                files.filter(path -> Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS))
                      .filter(path -> path.toString().matches("(?i).*\\.(png|gif|jpe?g)$"))
                      .sorted().forEach(path -> patterns.put(root.relativize(path).toString().replace('\\', '/'), path));
            } catch (IOException | java.io.UncheckedIOException unavailable) {
                System.err.println("Camouflage catalog unavailable: " + unavailable.getMessage());
            }
        }
    }

    private static String paintQuery(Entity entity) {
        var camo = entity.getCamouflage();
        if (camo == null || camo.hasDefaultCategory()) return "";
        String key = camo.isColourCamouflage() ? camo.getFilename() : camo.getCategory() + camo.getFilename();
        return "?paint=" + java.net.URLEncoder.encode(key, java.nio.charset.StandardCharsets.UTF_8)
              + "&angle=" + camo.getRotationAngle() + "&scale=" + camo.getScale();
    }

    private static Camouflage previewPaint(String query) {
        if (query == null || !query.startsWith("paint=")) return null;
        var parts = query.substring(6).split("&angle=|&scale=", -1);
        if (parts.length != 3) throw new IllegalArgumentException("Invalid paint preview.");
        return new Paint(java.net.URLDecoder.decode(parts[0], java.nio.charset.StandardCharsets.UTF_8),
              Integer.parseInt(parts[1]), Integer.parseInt(parts[2])).camouflage();
    }

    // Swing EntityImage uses accelerated images. Keep its grayscale mask and shading on a headless JVM.
    private static void paintSprite(java.awt.image.BufferedImage image, Camouflage camo) throws IOException {
        if (camo == null || camo.hasDefaultCategory()) return;
        int color = 0;
        java.awt.image.BufferedImage texture = null;
        if (camo.isColourCamouflage()) {
            color = PlayerColour.parseFromString(camo.getFilename()).getHex();
        } else {
            var file = PaintLibrary.patterns.get(camo.getCategory() + camo.getFilename());
            if (file == null || !Files.isRegularFile(file)) return;
            texture = javax.imageio.ImageIO.read(file.toFile());
            if (texture == null) return;
        }
        int w = image.getWidth(), h = image.getHeight();
        double scale = Math.max(0.1, camo.getScaleFactor());
        double cos = Math.cos(camo.getRotationRadians()) / scale, sin = Math.sin(camo.getRotationRadians()) / scale;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int pixel = image.getRGB(x, y), gray = pixel & 255;
            if ((pixel >>> 24) == 0 || (pixel & 0xffffff) != gray * 0x010101) continue;
            if (texture != null) {
                double dx = x + 0.5 - w * 0.5, dy = y + 0.5 - h * 0.5;
                color = texture.getRGB(mirror((dx*cos + dy*sin) / w, texture.getWidth()),
                      mirror((dy*cos - dx*sin) / h, texture.getHeight()));
            }
            int r = ((color >> 16) & 255) * gray / 255;
            int g = ((color >> 8) & 255) * gray / 255;
            int b = (color & 255) * gray / 255;
            image.setRGB(x, y, (pixel & 0xff000000) | (r << 16) | (g << 8) | b);
        }
    }

    private static int mirror(double position, int size) {
        int coordinate = Math.floorMod((int) Math.floor((position + 0.5) * size), size * 2);
        return coordinate < size ? coordinate : size * 2 - 1 - coordinate;
    }

    // Each public practice game owns a separate, single-use JVM. Nothing in this pool
    // shares MegaMek's process-wide server, Princess, or save directories with a room.
    private static final class SoloPool {
        static final boolean worker = Boolean.parseBoolean(System.getenv("TTC_SOLO_WORKER"));
        static final int idleSeconds = Integer.parseInt(System.getenv().getOrDefault("TTC_SOLO_IDLE_SECONDS", "1200"));
        static final String cookieName = "ttc_practice";
        static final String keyHeader = "X-Practice-Key";
        static final String startPath = "/api/setup/start";
        static final String endPath = "/api/setup/end";
        static final String returnPath = "/api/setup/return";
        private final List<String> workers;
        private final java.net.http.HttpClient client;
        private final java.util.concurrent.atomic.AtomicBoolean claimed = new java.util.concurrent.atomic.AtomicBoolean();
        private volatile String token;
        private volatile boolean retiring;
        private volatile long lastInput;
        private String fingerprint;

        SoloPool(boolean invitesOnly) {
            String hosts = System.getenv().getOrDefault("TTC_SOLO_WORKERS", "");
            workers = invitesOnly && !hosts.isBlank() ? List.of(hosts.split(",")) : List.of();
            if (worker && invitesOnly || idleSeconds < 10 || workers.stream().anyMatch(h -> !h.matches("[a-z0-9-]+:[0-9]+"))) {
                throw new IllegalArgumentException("Invalid practice pool configuration");
            }
            client = workers.isEmpty() ? null : java.net.http.HttpClient.newBuilder()
                  .version(java.net.http.HttpClient.Version.HTTP_1_1)
                  .connectTimeout(java.time.Duration.ofSeconds(3)).build();
        }

        // Setup orders refer to catalog positions. Never silently substitute a different unit.
        private synchronized String rosterHash(Catalog catalog) {
            if (fingerprint == null) {
                var hash = new java.util.zip.CRC32();
                for (var unit : catalog.summaries()) {
                    hash.update(unit.getName().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    hash.update(0);
                }
                fingerprint = Long.toHexString(hash.getValue());
            }
            return fingerprint;
        }

        private static void send(HttpExchange x, int status, Object data) throws IOException {
            var body = data instanceof byte[] bytes ? bytes : JSON.writeValueAsBytes(data);
            try (x) {
                x.getResponseHeaders().set("Cache-Control", "private, no-store");
                x.getResponseHeaders().set("Content-Type", "application/json");
                x.sendResponseHeaders(status, body.length);
                x.getResponseBody().write(body);
            }
        }

        private static void fail(HttpExchange x, int code, String message) throws IOException {
            send(x, code, Map.of("error", message));
        }

        private void retire() {
            retiring = true;
            token = null;
            // Compose replaces the entire worker process after the response has flushed.
            Thread.startVirtualThread(() -> {
                java.util.concurrent.locks.LockSupport.parkNanos(500_000_000L);
                System.exit(0);
            });
        }

        private void watch(String lease) {
            lastInput = System.nanoTime();
            token = lease;
            Thread.startVirtualThread(() -> {
                while (lease.equals(token)) {
                    java.util.concurrent.locks.LockSupport.parkNanos(1_000_000_000L);
                    if (System.nanoTime() - lastInput >= idleSeconds * 1_000_000_000L) {
                        retire();
                        return;
                    }
                }
            });
        }

        void serve(Catalog catalog, HttpExchange x) throws IOException {
            String path = x.getRequestURI().getPath();
            boolean post = "POST".equals(x.getRequestMethod());
            if (path.equals("/api/practice-ready") && !post) {
                boolean ready = MekSummaryCache.getInstance().isInitialized() && !retiring;
                send(x, ready ? 200 : 503, Map.of("ready", ready, "occupied", claimed.get()));
                return;
            }
            if (path.equals(startPath) && post) {
                if (!MekSummaryCache.getInstance().isInitialized() || !claimed.compareAndSet(false, true)) {
                    fail(x, 503, "Practice worker unavailable.");
                    return;
                }
                Reply reply;
                try {
                    if (!rosterHash(catalog).equals(x.getRequestHeaders().getFirst("X-Practice-Catalog"))) {
                        fail(x, 503, "Practice catalog mismatch.");
                        return;
                    }
                    reply = catalog.request(x);
                    if (reply.status() == 201) {
                        var lease = java.util.UUID.randomUUID().toString();
                        watch(lease);
                        x.getResponseHeaders().set(keyHeader, lease);
                    }
                } catch (IllegalArgumentException | com.fasterxml.jackson.core.JsonProcessingException invalid) {
                    reply = error(400, "Check your practice settings and force.");
                } catch (Exception failed) {
                    retire();
                    reply = error(500, "Practice could not start. Please try again.");
                } finally {
                    if (!retiring && token == null && catalog.game == null) claimed.set(false);
                }
                send(x, reply.status(), reply.body());
                return;
            }
            var lease = token;
            if (lease == null || !lease.equals(x.getRequestHeaders().getFirst(keyHeader))) {
                fail(x, 410, "This practice session has ended.");
                return;
            }
            if (path.startsWith("/api/server/") || path.startsWith("/api/matches/")) {
                fail(x, 403, "Practice is separate from hosted matches.");
                return;
            }
            if (post && path.equals(endPath)) {
                retire();
                send(x, 200, Map.of("setup", true));
            } else if (post && path.equals(returnPath)) {
                try {
                    var reply = catalog.returnFromSolo();
                    if (reply.status() == 200) retire();
                    send(x, reply.status(), reply.body());
                } catch (Exception failed) {
                    retire();
                    fail(x, 500, "Practice closed.");
                }
            } else {
                if (post || "1".equals(x.getRequestHeaders().getFirst("X-Practice-Input"))) lastInput = System.nanoTime();
                catalog.handle(x);
            }
        }

        private static String cookie(HttpExchange x) {
            for (var header : x.getRequestHeaders().getOrDefault("Cookie", List.of())) {
                for (var item : header.split(";")) {
                    var pair = item.strip().split("=", 2);
                    if (pair.length == 2 && pair[0].equals(cookieName)) return pair[1];
                }
            }
            return null;
        }

        private static void setCookie(HttpExchange x, String value) {
            String flags = "; Path=/api/; HttpOnly; SameSite=Strict";
            if ("https".equalsIgnoreCase(x.getRequestHeaders().getFirst("X-Forwarded-Proto"))) flags += "; Secure";
            x.getResponseHeaders().add("Set-Cookie", cookieName + "=" + (value == null ? "; Max-Age=0" : value) + flags);
        }

        private static void expired(HttpExchange x, boolean state) throws IOException {
            setCookie(x, null);
            if (state) send(x, 200, Map.of("setup", true, "invitesOnly", true, "practiceExpired", true));
            else fail(x, 410, "This practice session has ended.");
        }

        private final java.util.concurrent.atomic.AtomicInteger admissions = new java.util.concurrent.atomic.AtomicInteger();

        void route(Catalog catalog, HttpExchange x) throws IOException {
            String path = x.getRequestURI().getPath();
            if (path.equals("/api/deployment-idle")) {
                // Only docker exec inside the gateway can probe admission during maintenance.
                if (worker || !x.getRemoteAddress().getAddress().isLoopbackAddress()) {
                    fail(x, 404, "Unknown endpoint.");
                } else {
                    boolean idle = admissions.get() == 0 && catalog.drained();
                    send(x, idle ? 200 : 409, Map.of("idle", idle));
                }
                return;
            }
            boolean admission = !worker && (path.equals(startPath) || path.equals("/api/matches/create"));
            if (admission) admissions.incrementAndGet();
            try {
                if (admission && Files.exists(catalog.drainFlag)) {
                    fail(x, 503, "Maintenance in progress. Please retry shortly.");
                    return;
                }
                dispatch(catalog, x);
            } finally {
                if (admission) admissions.decrementAndGet();
            }
        }

        private void dispatch(Catalog catalog, HttpExchange x) throws IOException {
            if (worker) {
                serve(catalog, x);
                return;
            }
            if (workers.isEmpty()) {
                catalog.handle(x);
                return;
            }
            String path = x.getRequestURI().getPath();
            boolean state = path.equals("/api/state");
            boolean start = path.equals(startPath);
            if (state) x.getResponseHeaders().set("X-Practice-Idle", Integer.toString(idleSeconds));
            String session = cookie(x);
            if (path.equals("/api/practice-ready")) {
                fail(x, 404, "Unknown endpoint.");
                return;
            }
            if (catalog.seat(x) != null || (!start && session == null)
                  || path.startsWith("/api/catalog") || path.startsWith("/api/maps") || path.startsWith("/api/server/")) {
                catalog.handle(x);
                return;
            }
            if (path.startsWith("/api/matches/") || start && session != null) {
                fail(x, 409, "End your current practice game first.");
                return;
            }
            boolean post = "POST".equals(x.getRequestMethod());
            if (post && !"application/json".equalsIgnoreCase(x.getRequestHeaders().getFirst("Content-Type"))
                  || !post && (!"GET".equals(x.getRequestMethod()) || start)) {
                fail(x, 400, "Invalid practice request.");
                return;
            }
            byte[] data = post ? x.getRequestBody().readNBytes(65537) : new byte[0];
            if (data.length > 65536) {
                fail(x, 413, "Practice order is too large.");
                return;
            }
            int slot = -1;
            if (!start && session.matches("[0-9]{1,3}\\.[a-f0-9-]{36}")) {
                slot = Integer.parseInt(session.substring(0, session.indexOf('.')));
            }
            for (int i = 0; i < workers.size(); i++) {
                if (!start && i != slot) continue;
                String query = x.getRequestURI().getRawQuery();
                var address = java.net.URI.create("http://" + workers.get(i) + x.getRequestURI().getRawPath()
                      + (query == null ? "" : "?" + query));
                var req = java.net.http.HttpRequest.newBuilder(address).timeout(java.time.Duration.ofSeconds(start ? 90 : 30));
                if (post) req.header("Content-Type", "application/json").POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(data));
                if (start) req.header("X-Practice-Catalog", rosterHash(catalog));
                else req.header(keyHeader, session.substring(session.indexOf('.') + 1));
                if (state && "1".equals(x.getRequestHeaders().getFirst("X-Practice-Input"))) req.header("X-Practice-Input", "1");
                java.net.http.HttpResponse<byte[]> reply;
                try {
                    reply = client.send(req.build(), java.net.http.HttpResponse.BodyHandlers.ofByteArray());
                } catch (java.net.ConnectException unavailable) {
                    continue;
                } catch (InterruptedException | IOException unavailable) {
                    if (unavailable instanceof InterruptedException) Thread.currentThread().interrupt();
                    break;
                }
                int code = reply.statusCode();
                if (start && code == 503) continue;
                if (!start && code == 410) {
                    expired(x, state);
                    return;
                }
                if (start && code == 201) setCookie(x, i + "." + reply.headers().firstValue(keyHeader).orElseThrow());
                if (code == 200 && (path.equals(endPath) || path.equals(returnPath))) setCookie(x, null);
                if (state) x.getResponseHeaders().set("X-Practice-Active", "1");
                send(x, code, reply.body());
                return;
            }
            if (!start && (slot < 0 || slot >= workers.size())) {
                expired(x, state);
                return;
            }
            fail(x, 503, start ? "All practice slots are busy or warming up. Your roster is saved here. Try again shortly."
                  : "Practice is reconnecting.");
        }
    }

    private static final class Catalog {
        private final String targetFile;
        private final MekTileset sprites;
        private final Path webRoot;
        private final java.util.concurrent.CompletableFuture<BoardCatalog> boardCatalog = new java.util.concurrent.CompletableFuture<>();
        private final Map<String, Room> rooms = new java.util.concurrent.ConcurrentHashMap<>();
        private final Map<String, Seat> seats = new java.util.concurrent.ConcurrentHashMap<>();
        private final boolean invitesOnly = Boolean.parseBoolean(System.getenv("MEGAMEK_INVITES_ONLY"));
        private static final String SEAT_COOKIE = "ttc_seat";
        private volatile LiveGateway game;
        private volatile MekSummary[] summaries;
        private final Path roomIndex = Path.of(megamek.MMConstants.SAVEGAME_DIR, "ttc-room.json");
        private final Path drainFlag = roomIndex.resolveSibling(".ttc-drain");

        private synchronized boolean drained() {
            return Files.isRegularFile(drainFlag) && !recovering && recoveryError == null
                  && game == null && rooms.isEmpty() && seats.isEmpty() && Files.notExists(roomIndex)
                  && Files.notExists(roomIndex.resolveSibling("ttc-room.json.tmp"));
        }

        private volatile boolean recovering;
        private volatile String recoveryError;

        Catalog(String targetFile, Path webRoot) throws IOException {
            this.webRoot = webRoot;
            this.targetFile = targetFile;
            sprites = new MekTileset(new File("data/images/units"));
            sprites.loadFromFile("mekset.txt");
            if (Files.isRegularFile(Path.of("data/images/units/clan-fox/mekset.txt"))) {
                sprites.loadFromFile("clan-fox/mekset.txt");
            }
            MekSummaryCache.getInstance();
            recovering = Files.isRegularFile(roomIndex);
            Thread.startVirtualThread(() -> {
                try {
                    boardCatalog.complete(new BoardCatalog());
                } catch (Exception failure) {
                    boardCatalog.completeExceptionally(failure);
                }
            });
            if (recovering) Thread.startVirtualThread(() -> {
                try {
                    restoreRoom();
                } catch (Exception failure) {
                    recoveryError = "The saved match index could not be read. Check the gateway logs.";
                    failure.printStackTrace();
                } finally {
                    recovering = false;
                }
            });
        }

        private synchronized MekSummary[] summaries() {
            if (summaries == null) {
                summaries = MekSummaryCache.getInstance().getAllMeks();
            }
            return summaries;
        }

        private Entity load(int id) throws Exception {
            var entries = summaries();
            if (id < 0 || id >= entries.length) {
                throw new IllegalArgumentException("Unit is unavailable.");
            }
            var entry = entries[id];
            return new MekFileParser(entry.getSourceFile(), entry.getEntryName()).getEntity();
        }

        private Entity withSkills(RosterUnit unit) throws Exception {
            if (unit.piloting() < 0 || unit.piloting() > Crew.MAX_SKILL
                  || unit.gunnery() < 0 || unit.gunnery() > Crew.MAX_SKILL) {
                throw new IllegalArgumentException("Piloting and gunnery must be between 0 and " + Crew.MAX_SKILL + ".");
            }
            var entity = load(unit.id());
            applyTraits(entity, unit.traits());
            if (unit.paint() != null) entity.setCamouflage(unit.paint().camouflage());
            if (unit.deployRound() < 0 || unit.deployRound() > 40) throw new IllegalArgumentException("Choose a deployment delay from 0 to 40 rounds.");
            if (unit.ejection() != null) {
                if (!(entity instanceof Mek mek) || !mek.hasEjectSeat()) throw new IllegalArgumentException("No ejection seat on this unit.");
                var eject = unit.ejection();
                mek.setAutoEject(eject.automatic());
                mek.setCondEjectAmmo(eject.ammo());
                mek.setCondEjectEngine(eject.engine());
                mek.setCondEjectCTDest(eject.torso());
                mek.setCondEjectHeadshot(eject.head());
            }
            entity.setDeployRound(unit.deployRound());
            if (unit.hidden()) {
                if (!entity.canHide() || entity instanceof BattlefieldSupportAsset) throw new IllegalArgumentException("That unit cannot deploy hidden.");
                entity.setHidden(true);
            }
            if (unit.startMode() != null) {
                if (startingForms(entity).stream().noneMatch(form -> form.id() == unit.startMode())) {
                    throw new IllegalArgumentException("That unit cannot deploy in the selected configuration.");
                }
                entity.setConversionMode(unit.startMode());
            }
            if (entity instanceof IAero aero && entity.isAero()) {
                int height = unit.altitude() == null ? 3 : unit.altitude();
                int speed = unit.velocity() == null ? (height == 0 || aero.isSpheroid() || entity instanceof megamek.common.units.Jumpship ? 0 : entity instanceof LandAirMek ? 1 : 2) : unit.velocity();
                if (height < 0 || height > 10 || speed < 0 || speed > 2 * entity.getWalkMP() || (height == 0 && speed != 0)) {
                    throw new IllegalArgumentException("Use altitude 0 to 10 and a legal starting velocity. Landed units start at rest.");
                }
                if (height == 0) aero.land(); else aero.liftOff(height);
                aero.setCurrentVelocity(speed);
                aero.setNextVelocity(speed);
            } else if (unit.altitude() != null || unit.velocity() != null) {
                throw new IllegalArgumentException("Select a flight configuration first.");
            }
            if (entity instanceof BattlefieldSupportAsset asset) {
                if (unit.supportGrade() == SupportGrade.VETERAN
                      && (!asset.hasVeteranProfile() || asset.getVeteranSkill() == null)) {
                    throw new IllegalArgumentException("This Asset has no Veteran profile.");
                }
                asset.setVeteranCrew(unit.supportGrade() == SupportGrade.VETERAN);
                return asset;
            }
            if (unit.supportGrade() != null) throw new IllegalArgumentException("Use piloting and gunnery for conventional units.");
            var crew = entity.getCrew();
            if (crew != null) {
                for (int slot = 0; slot < crew.getSlotCount(); slot++) {
                    crew.setPiloting(unit.piloting(), slot);
                    crew.setGunnery(unit.gunnery(), slot);
                }
            }
            return entity;
        }

        private static boolean groundVehicleMode(EntityMovementMode mode) {
            return mode == EntityMovementMode.TRACKED || mode == EntityMovementMode.WHEELED
                  || mode == EntityMovementMode.HOVER;
        }

        private static boolean playableVehicleMode(EntityMovementMode mode) {
            return groundVehicleMode(mode) || mode == EntityMovementMode.NAVAL || mode == EntityMovementMode.HYDROFOIL
                  || mode == EntityMovementMode.SUBMARINE || mode == EntityMovementMode.VTOL || mode == EntityMovementMode.WIGE;
        }

        private static boolean groundInfantryMode(EntityMovementMode mode) {
            return mode == EntityMovementMode.INF_LEG || mode == EntityMovementMode.INF_MOTORIZED
                  || mode == EntityMovementMode.INF_JUMP || mode == EntityMovementMode.INF_UMU || groundVehicleMode(mode);
        }

        private SupportQuote quoteSupport(SupportQuoteOrder order) throws Exception {
            if (order == null) throw new IllegalArgumentException("Choose units or Strikes to price.");
            var units = order.units() == null ? List.<RosterUnit>of() : order.units();
            var strikes = priceStrikes(order.strikes(), order.hiddenAerospace());
            if (units.size() > 12 || units.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Choose up to 12 valid units.");
            }
            if (units.isEmpty() && strikes.isEmpty()) throw new IllegalArgumentException("Choose units or Strikes to price.");
            if (order.bvLimit() != null && order.bvLimit() < 1 || order.bspLimit() != null && order.bspLimit() < 1) {
                throw new IllegalArgumentException("Force limits must be positive whole numbers.");
            }
            // Attach the proposed force for native calculations that depend on friendly equipment, such as TAG.
            var game = new megamek.common.game.Game();
            var player = new Player(0, "Support quote");
            game.addPlayer(0, player);
            var force = new ArrayList<Entity>();
            for (var row : units) {
                var unit = withSkills(row);
                unit.setId(force.size() + 1);
                unit.setOwner(player);
                game.addEntity(unit);
                force.add(unit);
            }
            configurePeers(units, force);
            int bv = 0;
            int bsp = 0;
            var lines = new ArrayList<SupportQuoteLine>();
            for (var unit : force) {
                if (unit instanceof BattlefieldSupportAsset asset) {
                    var profile = supportProfile(asset, asset.isVeteranCrew());
                    bsp += profile.bsp();
                    if (order.bspLimit() == null) bv += profile.bv();
                    lines.add(new SupportQuoteLine(profile.bv(), profile));
                } else {
                    int cost = unit.calculateBattleValue(false, false);
                    bv += cost;
                    lines.add(new SupportQuoteLine(cost, null));
                }
            }
            for (var strike : strikes) {
                bsp += strike.bsp();
                if (order.bspLimit() == null) bv += strike.bv();
            }
            boolean over = (order.bvLimit() != null && bv > order.bvLimit())
                  || order.bspLimit() != null && (bsp > order.bspLimit()
                        || force.stream().filter(unit -> unit instanceof BattlefieldSupportAsset asset && supportHas(asset, "ECM"))
                              .count() > supportEcmLimit(order.bspLimit()));
            return new SupportQuote(lines, strikes, bv, bsp, over);
        }

        private static boolean playableSupport(MekSummary entry) {
            if (!entry.isBattlefieldSupportAsset()) return false;
            var type = entry.getBfsAssetType();
            var mode = entry.getBfsMovementMode();
            boolean infantry = type == BFSAssetType.CONV_INFANTRY || type == BFSAssetType.BATTLE_ARMOR;
            boolean emplacement = type == BFSAssetType.EMPLACEMENT && mode == EntityMovementMode.NONE;
            boolean movement = infantry ? mode == EntityMovementMode.INF_LEG || mode == EntityMovementMode.INF_MOTORIZED
                  || mode == EntityMovementMode.INF_JUMP : type == BFSAssetType.VEHICLE
                  && (mode == EntityMovementMode.TRACKED || mode == EntityMovementMode.WHEELED
                        || mode == EntityMovementMode.HOVER || mode == EntityMovementMode.VTOL);
            boolean directFire = entry.getBfsRange() != null && entry.getBfsRange().longRange() > 0
                  && entry.getBfsDamage() != null && entry.getBfsDamage().hits() > 0;
            boolean specialFire = entry.getBfsSpecialDetails().stream().anyMatch(special ->
                  isSpecial(special.code(), "Artillery") && BFSArtilleryType.fromString(special.value()) != null
                        || isSpecial(special.code(), "Arrow") && special.intValue().orElse(0) > 0);
            return (movement && entry.getBfsMp() > 0 || emplacement && entry.getBfsMp() == 0)
                  && (directFire || specialFire)
                  && entry.getBfsSpecialDetails().stream().allMatch(special -> noTurret(special.code())
                        || isSpecial(special.code(), "PRB") || isSpecial(special.code(), "TC") || isSpecial(special.code(), "TAG")
                        || isSpecial(special.code(), "Snow") || isSpecial(special.code(), "Sand")
                        || isSpecial(special.code(), "AI") || isSpecial(special.code(), "Night")
                        || isSpecial(special.code(), "RCA") || isSpecial(special.code(), "RFA") || isSpecial(special.code(), "BRA")
                        || isSpecial(special.code(), "APC") && special.intValue().orElse(0) > 0
                        || infantry && (isSpecial(special.code(), "Mechanized") || isSpecial(special.code(), "Zipline"))
                        || isSpecial(special.code(), "FireResistant") || isSpecial(special.code(), "AMS") || isSpecial(special.code(), "Crit-Seeker") || isSpecial(special.code(), "MFB") || isSpecial(special.code(), "MASH") || isSpecial(special.code(), "Commander")
                        || isSpecial(special.code(), "Spotter") || isSpecial(special.code(), "ECM") || isSpecial(special.code(), "NARC")
                        || isSpecial(special.code(), "Arrow") && special.intValue().orElse(0) > 0
                        || isSpecial(special.code(), "Artillery") && BFSArtilleryType.fromString(special.value()) != null
                        || isSpecial(special.code(), "IF") && special.intValue().orElse(0) > 0
                        || emplacement && (isSpecial(special.code(), "Immobile") || isSpecial(special.code(), "Spotter") || isSpecial(special.code(), "Popup"))
                        || infantry && (isSpecial(special.code(), "Nimble") || isSpecial(special.code(), "Spotter")
                              || isSpecial(special.code(), "Swarm")));
        }

        private static void checkMedium(Board board, List<Entity> force, List<SupportStrikeCard> strikes) {
            if (board.isSpace() && strikes != null && !strikes.isEmpty())
                throw new IllegalArgumentException("Ground support is unavailable in space.");
            for (var entity : force) {
                if (board.isSpace() && (!(entity instanceof IAero) || !entity.isAero() || entity.doomedInSpace()))
                    throw new IllegalArgumentException(entity.getShortName() + " needs a space-capable flight configuration.");
                if (board.isGround() && entity instanceof megamek.common.units.Jumpship)
                    throw new IllegalArgumentException("Select a space board for " + entity.getShortName() + ".");
            }
        }

        private List<Entity> loadForce(List<RosterUnit> roster, Set<OptionalRule> rules) throws Exception {
            if (roster == null || roster.isEmpty() || roster.size() > 12) {
                throw new IllegalArgumentException("Add between 1 and 12 units.");
            }
            var force = new ArrayList<Entity>();
            for (var unit : roster) {
                if (unit == null) throw new IllegalArgumentException("Invalid roster entry.");
                if (unit.hidden() && (rules == null || !rules.contains(OptionalRule.HIDDEN))) {
                    throw new IllegalArgumentException("Hidden deployment is disabled in this match.");
                }
                if (unit.traits() != null) for (String key : unit.traits().keySet()) {
                    var required = key.startsWith("spa:") ? OptionalRule.PILOT_SPAS
                          : key.startsWith("edge:") ? OptionalRule.EDGE
                          : key.startsWith("implant:") ? OptionalRule.IMPLANTS : OptionalRule.QUIRKS;
                    if (rules == null || !rules.contains(required)
                          && !(required == OptionalRule.IMPLANTS && rules.contains(OptionalRule.TRACK_IMPLANTS)))
                        throw new IllegalArgumentException(required + " disabled in this match.");
                }
                var entity = withSkills(unit);
                var mode = entity.getMovementMode();
                if (entity instanceof BattlefieldSupportAsset) {
                    if (!playableSupport(summaries()[unit.id()])) {
                        throw new IllegalArgumentException("This Asset still needs movement or Special rules before it can deploy.");
                    }
                } else if (!(entity instanceof Mek || entity instanceof ProtoMek || entity instanceof AeroSpaceFighter || entity instanceof SmallCraft || entity instanceof megamek.common.units.Jumpship)
                      && !(entity instanceof Tank && playableVehicleMode(mode))
                      && !(entity instanceof Infantry && groundInfantryMode(mode))) {
                    throw new IllegalArgumentException("Choose BattleMechs, ground vehicles, infantry, or battle armor.");
                }
                force.add(entity);
            }
            return force;
        }

        private synchronized Reply returnFromSolo() throws Exception {
            var active = game;
            if (active == null || active.soloServer == null) return error(409, "No solo match to close.");
            var finished = new boolean[1];
            SwingUtilities.invokeAndWait(() -> finished[0] = active.outcome != null && active.victoryPhaseReached);
            if (!finished[0]) return error(409, "The solo match is still running.");
            game = null;
            active.die();
            if (active.soloPrincess != null) active.soloPrincess.die();
            else active.soloOpponent.die();
            active.soloServer.die();
            return new Reply(200, Map.of("setup", true));
        }

        private static Reply battlefieldSupportUnavailable() {
            return new Reply(409, Map.of("error", "This server cannot start a match with the requested Battlefield Support version.",
                  "battlefieldSupportVersions", List.of()));
        }

        private List<String> mekTables;

        private synchronized Reply assignmentTables(int year) {
            if (year < 2000 || year > 3200) throw new IllegalArgumentException("Choose a year from 2000 to 3200.");
            var classic = RandomUnitGenerator.getInstance();
            var dynamic = RATGenerator.getInstance();
            if (!classic.isInitialized() || !dynamic.isInitialized()) {
                return new Reply(202, Map.of("loading", true));
            }
            if (mekTables == null) {
                var cache = MekSummaryCache.getInstance();
                var tables = classic.getRatMap();
                var available = new java.util.TreeSet<String>();
                // Include tables that roll on other tables, without recursing on cyclic references.
                boolean changed;
                do {
                    changed = false;
                    for (var entry : tables.entrySet()) {
                        if (available.contains(entry.getKey())) continue;
                        for (String name : entry.getValue().getUnits()) {
                            if (name.startsWith("@") ? available.contains(name.substring(1)) : isRatMek(cache.getMek(name))) {
                                changed |= available.add(entry.getKey());
                                break;
                            }
                        }
                    }
                } while (changed);
                mekTables = List.copyOf(available);
            }
            var factions = new java.util.TreeMap<String, String>();
            for (var faction : dynamic.getFactionList()) {
                if (faction.isActiveInYear(year)) factions.put(faction.getKey(), faction.getName(year));
            }
            return new Reply(200, Map.of("tables", mekTables, "factions", factions));
        }

        private List<RolledMek> rollOpposition(SetupOrder order) throws Exception {
            var pick = order.opfor();
            if (pick == null) return List.of();
            if (order.bot() == null || order.bot().mode() == BotMode.RANGE || pick.count() < 1 || pick.count() > 12
                  || (pick.table() == null) == (pick.faction() == null)) {
                throw new IllegalArgumentException("Choose a Princess controller, one RAT and 1 to 12 BattleMeks.");
            }
            UnitTable generated;
            if (pick.table() != null) {
                if (mekTables == null || !mekTables.contains(pick.table())) {
                    throw new IllegalArgumentException("Choose an available BattleMek table.");
                }
                generated = null;
            } else {
                var rat = RATGenerator.getInstance();
                var faction = rat.isInitialized() ? rat.getFaction(pick.faction()) : null;
                if (faction == null || pick.year() < 2000 || pick.year() > 3200 || !faction.isActiveInYear(pick.year())) {
                    throw new IllegalArgumentException("Choose an active faction for this year.");
                }
                rat.loadYear(pick.year());
                generated = UnitTable.findTable(faction, megamek.common.units.UnitType.MEK, pick.year(),
                      null, List.of(), 0, List.of(), List.of(), 0);
            }
            var result = new ArrayList<RolledMek>();
            var catalog = java.util.Arrays.asList(summaries());
            int remaining = order.bvLimit() == null ? Integer.MAX_VALUE : order.bvLimit();
            for (int i = 0; i < pick.count(); i++) {
                int budget = remaining;
                var rolls = generated == null
                      ? RandomUnitGenerator.getInstance().generate(1, pick.table(), m -> isRatMek(m) && m.getBV() <= budget)
                      : generated.generateUnits(1, m -> isRatMek(m) && m.getBV() <= budget);
                if (rolls.isEmpty()) throw new IllegalArgumentException(
                      "Could not fill the opposing force. Try another roll, a different table, fewer units or a higher BV limit.");
                var entry = rolls.getFirst();
                var unit = new MekFileParser(entry.getSourceFile(), entry.getEntryName()).getEntity();
                if (!(unit instanceof Mek)) throw new IllegalArgumentException("The selected table returned an unsupported unit.");
                remaining -= unit.calculateBattleValue(true, false);
                if (remaining < 0) throw new IllegalArgumentException("The opposing force exceeds the BV limit. Roll again.");
                int index = catalog.indexOf(entry);
                if (index < 0) throw new IllegalArgumentException("The rolled unit is no longer in the catalog.");
                result.add(new RolledMek(unit, index));
            }
            return result;
        }

        private static boolean isRatMek(MekSummary entry) {
            return entry != null && "Mek".equals(entry.getUnitType()) && entry.getBV() > 0;
        }

        private synchronized Reply start(SetupOrder order) throws Exception {
            if (game != null || !rooms.isEmpty()) return error(409, "This gateway already has an active match.");
            if (order == null) return error(400, "Choose a map layout.");
            if (SoloPool.worker) {
                if (order.bot() != null && order.bot().mode() != BotMode.STANDARD && order.bot().mode() != BotMode.RANGE)
                    return error(400, "Use Standard Princess or a range target for public practice.");
                if (order.units() == null || order.units().size() > 4 || order.opfor() != null && order.opfor().count() > 4)
                    return error(400, "Public practice supports up to four units per side.");
            }
            if (order.bot() != null && !order.bot().valid()) return error(400, "Check Princess settings and inference consent.");
            if (order.bspLimit() != null && order.bspLimit() < 1) return error(400, "Enter a positive whole-number BSP limit.");
            if (order.battlefieldSupportVersion() != null) return battlefieldSupportUnavailable();
            var strikes = Objects.requireNonNullElse(order.strikes(), List.<SupportStrikeCard>of());
            var air = strikes.stream().filter(card -> card != null && card.isAirStrikeOrBombing()).count();
            var artillery = strikes.stream().filter(card -> card != null && card.isHostedArtillery()).count();
            var cover = strikes.stream().filter(card -> card != null && card.kind == SupportStrikeKind.AIR_COVER).count();
            if (air > 1 || cover > 1 || air + artillery + cover != strikes.size()) {
                return error(409, "Solo Practice supports one air attack, one Air Cover card, and artillery purchases.");
            }
            var layout = BoardLayout.of(order.map(), order.layout());
            var force = loadForce(order.units(), order.optionalRules());
            if (force.stream().noneMatch(unit -> unit.shouldDeploy(0))) {
                throw new IllegalArgumentException("Select at least one unit for the initial solo deployment.");
            }
            var quote = quoteSupport(new SupportQuoteOrder(order.units(), order.bvLimit(), order.bspLimit(), strikes, false));
            if (quote.overBudget()) return error(400, "The force exceeds its BV or BSP limit.");
            var opposition = rollOpposition(order);
            var board = boardCatalog.get().takeLayout(layout);
            checkMedium(board, force, strikes);
            SheetGrid.of(board, layout).validate(board, strikes);
            if (board.isSpace()) {
                if (!opposition.isEmpty() || order.bot() != null && order.bot().mode() != BotMode.RANGE)
                    return error(400, "Choose a range target for solo space practice.");
                var first = order.units().getFirst();
                var dummy = loadForce(List.of(first), order.optionalRules()).getFirst();
                dummy.setDeployRound(0);
                dummy.setHidden(false);
                ((IAero) dummy).setCurrentVelocity(0);
                ((IAero) dummy).setNextVelocity(0);
                opposition = List.of(new RolledMek(dummy, first.id()));
            }
            game = startGame("setup", targetFile, order, force, board, opposition);
            return new Reply(201, Map.of("started", true));
        }

        private Seat seat(HttpExchange exchange) {
            for (var header : exchange.getRequestHeaders().getOrDefault("Cookie", List.of())) {
                for (var item : header.split(";")) {
                    var pair = item.strip().split("=", 2);
                    if (pair.length == 2 && pair[0].equals(SEAT_COOKIE)) return seats.get(pair[1]);
                }
            }
            return null;
        }

        private void setSeatCookie(HttpExchange exchange, Seat seat) {
            String cookie = SEAT_COOKIE + "=" + (seat == null ? "" : seat.token) + "; Path=/; HttpOnly; SameSite=Strict";
            cookie += seat == null ? "; Max-Age=0" : "; Max-Age=2592000";
            if ("https".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("X-Forwarded-Proto"))) cookie += "; Secure";
            exchange.getResponseHeaders().add("Set-Cookie", cookie);
        }

        private static String playerName(String name) {
            if (name == null || name.isBlank() || name.length() > 40 || name.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Enter a player name of up to 40 characters.");
            }
            return name.strip();
        }

        private void persistRoom(Room room) throws IOException {
            Files.createDirectories(roomIndex.getParent());
            var temporary = roomIndex.resolveSibling("ttc-room.json.tmp");
            JSON.writeValue(temporary.toFile(), new SavedRoom(room.code, room.settings,
                  room.players.stream().map(Seat::saved).toList()));
            Files.move(temporary, roomIndex, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }

        private void restoreRoom() throws Exception {
            var saved = JSON.readValue(roomIndex.toFile(), SavedRoom.class);
            if (!saved.code().matches("[A-F0-9]{12}")) throw new IOException("Invalid saved match code.");
            if (saved.settings().battlefieldSupportVersion() != null) {
                throw new IOException("This server cannot recover the saved Battlefield Support version.");
            }
            var room = new Room(saved, null);
            room.starting = Files.isRegularFile(room.savePath());
            if (!room.starting) room.board = boardCatalog.join().takeLayout(saved.settings().layout());
            rooms.put(room.code, room);
            room.players.forEach(seat -> seats.put(seat.token, seat));
            if (room.starting) launchRoom(room, true);
        }

        private synchronized Reply createRoom(HttpExchange exchange, HostOrder order) throws Exception {
            if (seat(exchange) != null) return error(409, "This browser already has a match seat.");
            if (order == null || (order.bvLimit() != null && order.bvLimit() < 1)
                  || (order.bspLimit() != null && order.bspLimit() < 1)) {
                return error(400, "Choose a map and positive limits for any BV or BSP caps.");
            }
            if (recoveryError != null) return error(409, recoveryError);
            if (game != null || !rooms.isEmpty()) {
                return error(409, "This gateway already has a game or hosted match.");
            }
            if (order.battlefieldSupportVersion() != null) return battlefieldSupportUnavailable();
            String name = playerName(order.name());
            var layout = BoardLayout.of(order.map(), order.layout());
            var board = boardCatalog.get().takeLayout(layout);
            int playerCount = order.playerCount() == null ? 2 : order.playerCount();
            if (playerCount < 2) return error(400, "Choose at least two players.");
            var scenario = Objects.requireNonNullElse(order.scenario(), MatchScenario.SKIRMISH);
            var settings = new HostOrder(name, layout.boards.getFirst(), order.bvLimit(), order.doubleBlind(), layout,
                  order.doubleBlind() && order.tacticalSensors(), scenario, playerCount, order.asyncReports(),
                  Boolean.TRUE.equals(order.totalWarfare()), null, order.bspLimit(), order.calledShots(), order.optionalRules(), order.environment(), order.victoryRules());
            String code = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
            var room = new Room(new SavedRoom(code, settings, List.of(new SavedSeat(UUID.randomUUID().toString(),
                  name, 0, 1, null, 0, null, List.of(), List.of(), null))), board);
            persistRoom(room);
            if (rooms.putIfAbsent(room.code, room) != null) return error(409, "Could not allocate an invite code. Try again.");
            seats.put(room.host.token, room.host);
            setSeatCookie(exchange, room.host);
            return new Reply(201, roomView(room.host));
        }

        private Reply joinRoom(HttpExchange exchange, JoinOrder order) throws IOException {
            if (seat(exchange) != null) return error(409, "This browser already has a match seat.");
            if (order == null || order.code() == null) return error(400, "Enter the invite code.");
            var room = rooms.get(order.code().trim().toUpperCase(Locale.ROOT));
            if (room == null) return error(404, "That invite is unavailable.");
            synchronized (room) {
                if (rooms.get(room.code) != room || room.starting || room.server != null || room.players.size() >= room.settings.playerCount()) {
                    return error(409, "This match no longer has an open seat.");
                }
                String name = playerName(order.name());
                if (room.players.stream().anyMatch(player -> player.name.equalsIgnoreCase(name))) {
                    return error(400, "Choose a different player name.");
                }
                int id = java.util.stream.IntStream.range(1, room.settings.playerCount())
                      .filter(candidate -> room.players.stream().noneMatch(player -> player.id == candidate))
                      .findFirst().orElseThrow();
                var guest = new Seat(new SavedSeat(UUID.randomUUID().toString(), name, id, id % 2 + 1, null, 0, null, List.of(), List.of(), null), room);
                room.players.add(guest);
                try {
                    persistRoom(room);
                } catch (IOException failure) {
                    room.players.remove(guest);
                    throw failure;
                }
                seats.put(guest.token, guest);
                setSeatCookie(exchange, guest);
                return new Reply(201, roomView(guest));
            }
        }

        private Map<String, Object> roomView(Seat seat) {
            var room = seat.room;
            var view = new LinkedHashMap<String, Object>();
            view.put("code", room.code);
            view.put("map", room.settings.map());
            view.put("mapName", BoardCatalog.label(room.settings.layout()));
            view.put("layout", room.settings.layout());
            view.put("bvLimit", room.settings.bvLimit());
            view.put("bspLimit", room.settings.bspLimit());
            view.put("doubleBlind", room.settings.doubleBlind());
            if (room.settings.victoryRules() != null) view.put("victoryRules", room.settings.victoryRules());
            if (room.settings.environment() != null) view.put("environment", room.settings.environment());
            view.put("optionalRules", room.settings.optionalRules() == null ? Set.of() : room.settings.optionalRules());
            view.put("calledShots", room.settings.calledShots());
            view.put("tacticalSensors", room.settings.tacticalSensors());
            view.put("scenario", room.settings.scenario().label);
            view.put("totalWarfare", room.settings.usesTotalWarfare());
            view.put("playerCount", room.settings.playerCount());
            view.put("asyncReports", room.settings.asyncReports());
            view.put("host", seat == room.host);
            var roster = seat.roster;
            view.put("ready", roster != null);
            view.put("roster", roster);
            var strikes = new ArrayList<String>();
            for (int i = 0; i < seat.strafingPurchases; i++) strikes.add("STRAFING");
            if (seat.minefield != null) strikes.add(seat.minefield.name());
            seat.additionalMines.forEach(card -> strikes.add(card.name()));
            seat.aerospace.forEach(card -> strikes.add(card.name()));
            view.put("strikes", strikes);
            view.put("players", room.players.stream().map(player -> Map.of("name", player.name,
                  "id", player.id, "team", player.team, "zone", player.zone == null ? Board.START_NONE : player.zone, "ready", player.roster != null)).toList());
            view.put("starting", room.starting);
            view.put("started", room.server != null);
            view.put("recovered", room.recovered);
            view.put("error", room.error);
            return view;
        }

        private Reply roomState(Seat seat) throws Exception {
            var view = roomView(seat);
            var client = seat.client;
            if (seat.room.server != null && seat.recoveredOutcome != null) {
                return new Reply(200, Map.of("room", view, "gameId", seat.room.code, "victory", seat.recoveredOutcome));
            }
            if (seat.room.server == null || client == null) return new Reply(200, Map.of("room", view));
            var reply = new Reply[1];
            SwingUtilities.invokeAndWait(() -> reply[0] = client.state());
            if (reply[0].status() != 200) {
                view.put("connectionLost", !client.isConnected());
                return new Reply(200, Map.of("room", view));
            }
            com.fasterxml.jackson.databind.node.ObjectNode body = JSON.valueToTree(reply[0].body());
            body.set("room", JSON.valueToTree(view));
            return new Reply(200, body);
        }

        private Reply readyRoom(Seat seat, ReadyOrder order) throws Exception {
            if (order == null) return error(400, "Submit a force.");
            var room = seat.room;
            synchronized (room) {
                if (!seats.containsKey(seat.token) || room.starting || room.server != null) {
                    return error(409, "This roster can no longer be edited.");
                }
                var strikes = Objects.requireNonNullElse(order.strikes(), List.<SupportStrikeCard>of());
                var fields = strikes.stream().filter(card -> card != null && card.kind == SupportStrikeKind.MINEFIELD).toList();
                int strafing = (int) strikes.stream().filter(card -> card == SupportStrikeCard.STRAFING).count();
                var aerospace = strikes.stream().filter(card -> card != null && (card.isAirStrikeOrBombing()
                      || card.kind == SupportStrikeKind.AIR_COVER || card.isHostedArtillery())).toList();
                if (fields.size() + strafing + aerospace.size() != strikes.size()) {
                    return error(409, "Choose supported aerospace, artillery, or minefield Strikes.");
                }
                checkMedium(room.board, loadForce(order.units(), room.settings.optionalRules()), strikes);
                SheetGrid.of(room.board, room.settings.layout()).validate(room.board, strikes);
                var quote = quoteSupport(new SupportQuoteOrder(order.units(), room.settings.bvLimit(),
                      room.settings.bspLimit(), strikes, false));
                if (quote.overBudget()) return error(400, "The force exceeds its BV or BSP limit.");
                updateRoster(seat, List.copyOf(order.units()), strafing, fields.isEmpty() ? null : fields.getFirst(), aerospace, fields.stream().skip(1).toList());
                return new Reply(200, roomView(seat));
            }
        }

        private Reply unreadyRoom(Seat seat) throws IOException {
            var room = seat.room;
            synchronized (room) {
                if (!seats.containsKey(seat.token) || room.starting || room.server != null) {
                    return error(409, "This roster can no longer be edited.");
                }
                updateRoster(seat, null, 0, null, List.of(), List.of());
                return new Reply(200, roomView(seat));
            }
        }

        private void updateRoster(Seat seat, List<RosterUnit> roster, int strafingPurchases, SupportStrikeCard minefield, List<SupportStrikeCard> aerospace, List<SupportStrikeCard> additionalMines) throws IOException {
            var prior = seat.roster;
            int priorStrafing = seat.strafingPurchases;
            var priorMinefield = seat.minefield;
            var priorAdditionalMines = seat.additionalMines;
            var priorAerospace = seat.aerospace;
            seat.roster = roster;
            seat.strafingPurchases = strafingPurchases;
            seat.minefield = minefield;
            seat.additionalMines = additionalMines;
            seat.aerospace = aerospace;
            try {
                persistRoom(seat.room);
            } catch (IOException failure) {
                seat.roster = prior;
                seat.strafingPurchases = priorStrafing;
                seat.minefield = priorMinefield;
                seat.additionalMines = priorAdditionalMines;
                seat.aerospace = priorAerospace;
                throw failure;
            }
        }

        private Reply assignTeam(Seat seat, TeamOrder order) throws IOException {
            var room = seat.room;
            synchronized (room) {
                if (seat != room.host || !seats.containsKey(seat.token) || room.starting || room.server != null) {
                    return error(403, "Only the host can assign teams before launch.");
                }
                if (order == null || order.team() < 1 || order.team() >= Player.TEAM_NAMES.length) return error(400, "Choose a numbered MegaMek team.");
                var player = room.players.stream().filter(candidate -> candidate.id == order.seat()).findFirst();
                if (player.isEmpty()) return error(404, "That player has left the lobby.");
                if (order.zone() != null && (order.zone() < Board.START_NONE || order.zone() > Board.START_CENTER)) {
                    return error(400, "Choose a valid deployment zone.");
                }
                var priorZone = player.get().zone;
                if (order.zone() != null) player.get().zone = order.zone() == Board.START_NONE ? null : order.zone();
                int prior = player.get().team;
                player.get().team = order.team();
                try {
                    persistRoom(room);
                } catch (IOException failure) {
                    player.get().team = prior;
                    player.get().zone = priorZone;
                    throw failure;
                }
                return new Reply(200, roomView(seat));
            }
        }

        private Reply leaveRoom(HttpExchange exchange, Seat seat) throws IOException {
            var room = seat.room;
            synchronized (room) {
                if (!seats.containsKey(seat.token) || room.starting) return error(409, "Wait for the match to finish starting.");
                if (seat == room.host) {
                    Files.deleteIfExists(roomIndex);
                    room.players.forEach(player -> seats.remove(player.token));
                    if (room.server != null) {
                        room.players.stream().map(player -> player.client).filter(Objects::nonNull).forEach(LiveGateway::die);
                        room.server.die();
                    }
                    rooms.remove(room.code, room);
                    Files.deleteIfExists(room.savePath());
                } else {
                    if (room.server != null) return error(409, "Only the host can close a running match.");
                    int index = room.players.indexOf(seat);
                    room.players.remove(seat);
                    try {
                        persistRoom(room);
                    } catch (IOException failure) {
                        room.players.add(index, seat);
                        throw failure;
                    }
                    seats.remove(seat.token);
                }
                setSeatCookie(exchange, null);
                return new Reply(200, Map.of("left", true));
            }
        }

        private Reply startRoom(Seat seat) {
            var room = seat.room;
            synchronized (room) {
                if (seat != room.host) return error(403, "Only the host can start the match.");
                if (!seats.containsKey(seat.token) || room.starting || room.server != null
                      || room.players.size() != room.settings.playerCount()
                      || room.players.stream().anyMatch(player -> player.roster == null)) {
                    return error(409, "All seats must be filled and all players must submit their forces.");
                }
                if (room.players.stream().map(player -> player.team).distinct().count() < 2) {
                    return error(400, "Assign players to at least two different teams.");
                }
                if (room.settings.bspLimit() != null) {
                    var ecmByTeam = new HashMap<Integer, Integer>();
                    for (var player : room.players) {
                        for (var row : player.roster) {
                            if (summaries()[row.id()].getBfsSpecialDetails().stream().anyMatch(special -> isSpecial(special.code(), "ECM"))) {
                                int count = ecmByTeam.merge(player.team, 1, Integer::sum);
                                if (count > supportEcmLimit(room.settings.bspLimit())) {
                                    return error(400, "Team " + player.team + " exceeds its Battlefield Support ECM limit.");
                                }
                            }
                        }
                    }
                }
                room.error = null;
                room.starting = true;
            }
            Thread.startVirtualThread(() -> launchRoom(room, Files.isRegularFile(room.savePath())));
            return new Reply(202, roomView(seat));
        }

        private void launchRoom(Room room, boolean resume) {
            Server server = null;
            var clients = new ArrayList<LiveGateway>();
            try {
                ManagedGame manager = new ManagedGame() {
                    @Override
                    public void applyBoardSettings() {
                        getGame().setBoard(room.board);
                        initializeBoardElevators();
                        if (!getGame().getIndustrialElevators().isEmpty()) sendIndustrialElevatorUpdate();
                    }

                    @Override
                    protected void prepareForCurrentPhase() {
                        if (!resume && getGame().getPhase().isInitiativeReport()) {
                            int round = getGame().getRoundCount();
                            for (var unit : getGame().getEntitiesVector()) {
                                if (!unit.isDeployed() && !unit.isDestroyed() && unit.getDeployRound() < round) unit.setDeployRound(round);
                            }
                            getGame().setupDeployment();
                        }
                        super.prepareForCurrentPhase();
                        if (!resume && getGame().getPhase().isDeployment() && getGame().getTurnsList().isEmpty()) {
                            var turns = new ArrayList<GameTurn>();
                            for (var seat : room.players) {
                                for (var unit : getGame().getEntitiesVector()) {
                                    if (unit.getOwnerId() != seat.id || !unit.shouldDeploy(getGame().getRoundCount())) continue;
                                    unit.setDone(false);
                                    turns.add(new megamek.common.turns.SpecificEntityTurn(seat.id, unit.getId()));
                                }
                            }
                            if (!turns.isEmpty()) {
                                getGame().setTurnVector(turns);
                                send(getPacketHelper().createTurnListPacket());
                            }
                        }
                    }

                    @Override
                    protected void executeCurrentPhase() {
                        var phase = getGame().getPhase();
                        super.executeCurrentPhase();
                        if (phase == getGame().getPhase()
                              && (phase.isDeployment() || phase.isMovement() || phase.isFiring()
                                    || phase.isPhysical() || phase.isVictory())) {
                            saveGame(room.saveName(), false);
                        }
                    }
                };
                var nativeGame = manager.getGame();
                if (!resume) initializeMatch(room, nativeGame);
                server = new Server(null, 0, manager, false, null, null, true);
                if (resume) {
                    if (!server.loadGame(room.savePath().toFile(), false)) throw new IOException("Could not read the match checkpoint.");
                    var restored = manager.getGame();
                    room.board = restored.getBoard();
                    if (restored.getPhase().isVictory()) {
                        for (var player : room.players) {
                            player.recoveredOutcome = matchOutcome(restored, restored.getPlayer(player.id), "");
                        }
                        room.recovered = true;
                        room.server = server;
                        return;
                    }
                }
                manager.bombingBoard = room.board.getBoardId();
                manager.fortifiedDefense = room.settings.scenario() == MatchScenario.FORTIFIED;
                for (var seat : room.players) {
                    if (seat.strafingPurchases > 0) manager.hostedStrafing.put(seat.id, seat.strafingPurchases);
                    if (seat.minefield != null) {
                        var mines = new ArrayList<SupportStrikeCard>();
                        mines.add(seat.minefield);
                        mines.addAll(seat.additionalMines);
                        manager.boughtMines.put(seat.id, List.copyOf(mines));
                    }
                    var air = seat.aerospace.stream().filter(card -> !card.isHostedArtillery()).toList();
                    if (!air.isEmpty()) manager.hostedAirCards.put(seat.id, air);
                    manager.installArtillery(seat.id, seat.aerospace, room.board, room.settings.layout());
                }
                boolean hasSupport = !manager.hostedStrafing.isEmpty() || !manager.boughtMines.isEmpty() || manager.aerospaceBattle() || !manager.hostedArtillery.isEmpty();
                for (var unit : manager.getGame().getEntitiesVector()) {
                    if (unit instanceof BattlefieldSupportAsset asset) {
                        manager.registerSupportAsset(asset);
                        hasSupport = true;
                    } else if (hasMountedTag(unit)) {
                        hasSupport = true;
                    }
                }
                for (var player : room.players) {
                    var client = new LiveGateway(player.name, server.getPort());
                    clients.add(client);
                    client.localMatch = manager;
                    client.comms = player.comms;
                    client.asyncReports = room.settings.asyncReports();
                    if (hasSupport || coreUrbanBoard(manager, room.board)) client.supportManager = manager;
                    if (!client.connect() || !waitForPlayer(client)) {
                        throw new IOException("Could not connect a hosted player.");
                    }
                    player.client = client;
                }
                if (!resume) clients.forEach(client -> client.sendDone(true));
                room.recovered = resume;
                room.server = server;
            } catch (Exception failure) {
                failure.printStackTrace();
                room.error = resume ? "The saved match could not be recovered. Try starting again."
                      : "MegaMek could not start the hosted match. Try again.";
            } finally {
                if (room.server == null) {
                    clients.forEach(LiveGateway::die);
                    room.players.forEach(player -> {
                        player.client = null;
                        player.recoveredOutcome = null;
                    });
                    if (server != null) server.die();
                }
                room.starting = false;
            }
        }

        private void initializeMatch(Room room, megamek.common.game.Game game) throws Exception {
            var options = game.getOptions();
            var scenario = room.settings.scenario();
            setRuleset(game, room.settings.usesTotalWarfare());
            applyOptionalRules(game, room.settings.optionalRules());
            options.getOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_CALLED_SHOTS).setValue(room.settings.calledShots());
            options.getOption(OptionsConstants.BASE_WALK_ON_DEPLOYMENT).setValue(false);
            options.getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(room.settings.doubleBlind());
            options.getOption(OptionsConstants.ADVANCED_TAC_OPS_SENSORS).setValue(room.settings.tacticalSensors());
            options.getOption(OptionsConstants.ADVANCED_TEAM_VISION).setValue(true);
            if (scenario.roundLimit > 0) {
                options.getOption(OptionsConstants.VICTORY_USE_GAME_TURN_LIMIT).setValue(true);
                options.getOption(OptionsConstants.VICTORY_GAME_TURN_LIMIT).setValue(scenario.roundLimit);
            }
            if (room.settings.victoryRules() != null) room.settings.victoryRules().apply(game);
            game.setBoard(room.board);
            game.setPhase(GamePhase.LOUNGE);
            // Entering the lounge resets the native planetary conditions.
            if (room.settings.environment() != null) room.settings.environment().apply(game);
            for (var seat : room.players) {
                var player = new Player(seat.id, seat.name);
                player.setGhost(true);
                player.setTeam(seat.team);
                int edge = switch (seat.team) {
                    case 1 -> scenario.firstEdge;
                    case 2 -> scenario.secondEdge;
                    case 3 -> Board.START_W;
                    case 4 -> Board.START_E;
                    case 5 -> Board.START_NW;
                    default -> throw new IllegalArgumentException("Invalid team.");
                };
                player.setStartingPos(seat.zone == null ? edge : seat.zone);
                player.setStartWidth(2);
                game.addPlayer(seat.id, player);
                boolean commander = room.settings.victoryRules() != null && room.settings.victoryRules().commanders();
                var force = loadForce(seat.roster, room.settings.optionalRules());
                for (var unit : force) {
                    if (commander) {
                        unit.setCommander(true);
                        commander = false;
                    }
                    unit.setId(game.getNextEntityId());
                    unit.setOwner(player);
                    unit.setDeployed(false);
                    game.addEntity(unit);
                }
                configurePeers(seat.roster, force);
            }
        }

        private static boolean waitForPlayer(LiveGateway client) throws Exception {
            for (int attempt = 0; attempt < 80; attempt++) {
                var joined = new boolean[1];
                SwingUtilities.invokeAndWait(() -> joined[0] = client.isConnected() && client.getLocalPlayer() != null);
                if (joined[0]) return true;
                Thread.sleep(100);
            }
            return false;
        }

        private Reply roomRequest(HttpExchange exchange, String path) throws Exception {
            if (!"POST".equals(exchange.getRequestMethod())) return error(405, "Expected POST.");
            if (!"application/json".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Content-Type"))) {
                return error(415, "Expected application/json.");
            }
            byte[] body = exchange.getRequestBody().readNBytes(65537);
            if (body.length > 65536) return error(413, "Match request is too large.");
            if (path.equals("/api/matches/create")) return createRoom(exchange, JSON.readValue(body, HostOrder.class));
            if (path.equals("/api/matches/join")) return joinRoom(exchange, JSON.readValue(body, JoinOrder.class));
            var seat = seat(exchange);
            if (seat == null) return error(401, "Join a match first.");
            return switch (path) {
                case "/api/matches/ready" -> readyRoom(seat, JSON.readValue(body, ReadyOrder.class));
                case "/api/matches/unready" -> unreadyRoom(seat);
                case "/api/matches/start" -> startRoom(seat);
                case "/api/matches/team" -> assignTeam(seat, JSON.readValue(body, TeamOrder.class));
                case "/api/matches/leave" -> leaveRoom(exchange, seat);
                default -> error(404, "Unknown match action.");
            };
        }

        private synchronized Reply connect(ServerConnection target) throws Exception {
            if (game != null || !rooms.isEmpty()) return error(409, "A game or server connection is already active.");
            if (target == null || target.host() == null || !target.host().matches("[A-Za-z0-9.:%_-]{1,253}")
                  || target.port() < 1 || target.port() > 65535 || target.name() == null
                  || target.name().isBlank() || target.name().length() > 40
                  || target.name().chars().anyMatch(Character::isISOControl)) {
                return error(400, "Enter a host, a port from 1 to 65535, and a player name.");
            }
            var client = new LiveGateway(new ServerConnection(target.host(), target.port(), target.name().strip()));
            boolean keep = false;
            var attempt = new java.util.concurrent.FutureTask<Boolean>(client::connect);
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(8);
            Thread.startVirtualThread(attempt);
            try {
                if (!attempt.get(8, java.util.concurrent.TimeUnit.SECONDS)) {
                    return error(502, "Could not connect to that MegaMek server.");
                }
                while (System.nanoTime() < deadline) {
                    var joined = new boolean[1];
                    SwingUtilities.invokeAndWait(() -> joined[0] = client.isConnected() && client.getLocalPlayer() != null);
                    if (joined[0]) {
                        game = client;
                        keep = true;
                        return new Reply(201, Map.of("connected", true));
                    }
                    Thread.sleep(100);
                }
                return error(504, "The server did not complete the MegaMek handshake. Check the port and version.");
            } catch (java.util.concurrent.TimeoutException timeout) {
                return error(504, "The connection timed out. Check the host and port.");
            } finally {
                if (!keep) {
                    attempt.cancel(true);
                    client.die();
                }
            }
        }

        private synchronized Reply disconnect() {
            var client = game;
            if (client == null || client.remoteAddress == null) return error(409, "No external server connection is active.");
            client.die();
            game = null;
            return new Reply(200, Map.of("disconnected", true));
        }

        private Reply request(HttpExchange exchange) throws Exception {
            String route = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
            if (route.equals("GET /api/state")) {
                var seat = seat(exchange);
                return seat == null ? new Reply(200, Map.of("setup", true, "invitesOnly", invitesOnly))
                      : withComms(roomState(seat), exchange, seat, seat.client);
            }
            if (route.equals("GET /api/catalog/paint")) {
                return new Reply(200, Map.of("colors", PaintLibrary.colors, "patterns", PaintLibrary.patterns.keySet()));
            }
            if (route.equals("GET /api/catalog")) {
                if (summaries == null && !MekSummaryCache.getInstance().isInitialized()) {
                    return new Reply(202, Map.of("loading", true));
                }
                var entries = summaries();
                var units = new ArrayList<CatalogUnit>();
                for (int i = 0; i < entries.length; i++) {
                    var entry = entries[i];
                    String type = entry.getUnitType();
                    var mode = entry.getMoveMode();
                    boolean deployable = Set.of("Mek", "ProtoMek", "Conventional Fighter", "AeroSpaceFighter", "Small Craft", "Dropship", "Jumpship", "Warship", "Space Station").contains(type)
                          || Set.of("Tank", "Naval", "VTOL").contains(type) && playableVehicleMode(mode)
                          || ("Infantry".equals(type) || "BattleArmor".equals(type)) && groundInfantryMode(mode);
                    units.add(new CatalogUnit(i, entry.getName(), type, entry.getTons(), entry.getBV(), deployable,
                          entry.getTechBase(), entry.getYear(),
                          entry.getYear() > 0 ? megamek.common.eras.Eras.getEra(entry.getYear()).name() : "",
                          entry.getOmni(), entry.isBattlefieldSupportAsset(), entry.getBfsVeteranBv() > 0, playableSupport(entry)));
                }
                units.sort(java.util.Comparator.comparing(CatalogUnit::name, String.CASE_INSENSITIVE_ORDER));
                return new Reply(200, Map.of("units", units, "maxSkill", Crew.MAX_SKILL,
                      "princessModel", !invitesOnly && Boolean.parseBoolean(System.getenv("TTC_PRINCESS_ENABLED"))
                            ? Objects.toString(System.getenv("TTC_PRINCESS_MODEL"), "") : "", "battlefieldSupportVersions", List.of(),
                      "strikes", Arrays.stream(SupportStrikeCard.values()).map(SupportStrikeCard::price).toList()));
            }
            if (route.equals("GET /api/maps")) {
                if (!boardCatalog.isDone()) return new Reply(202, Map.of("loading", true));
                return new Reply(200, Map.of("maps", boardCatalog.get().choices(), "defaultMap", GRASSLANDS));
            }
            if (route.equals("POST /api/maps/preview")) {
                if (!"application/json".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Content-Type"))) {
                    return error(415, "Expected application/json.");
                }
                byte[] body = exchange.getRequestBody().readNBytes(8193);
                if (body.length > 8192) return error(413, "Map layout is too large.");
                var layout = BoardLayout.of(null, JSON.readValue(body, BoardLayout.class));
                var catalog = boardCatalog.get();
                var seat = seat(exchange);
                if (seat != null && !seat.room.starting && seat.room.server == null && seat.room.board != null
                      && layout.equals(seat.room.settings.layout())) {
                    return new Reply(200, catalog.describeLayout(layout, seat.room.board));
                }
                return new Reply(200, catalog.preview(layout));
            }
            if (route.equals("GET /api/maps/preview")) {
                String query = exchange.getRequestURI().getRawQuery();
                if (query == null || !query.startsWith("id=")) return error(400, "Choose a map to preview.");
                String id = java.net.URLDecoder.decode(query.substring(3), java.nio.charset.StandardCharsets.UTF_8);
                var catalog = boardCatalog.get();
                var board = catalog.load(id);
                return new Reply(200, Map.of("name", catalog.label(id), "width", board.getWidth(),
                      "height", board.getHeight(), "terrain", mapTerrain(board), "ground", board.isGround()));
            }
            if (route.startsWith("GET /api/catalog/rats/")) {
                return assignmentTables(Integer.parseInt(route.substring("GET /api/catalog/rats/".length())));
            }
            if (route.startsWith("GET /api/catalog/")) {
                int id = Integer.parseInt(route.substring("GET /api/catalog/".length()));
                var entity = load(id);
                if (entity instanceof BattlefieldSupportAsset asset) {
                    var profiles = new ArrayList<SupportProfile>();
                    profiles.add(supportProfile(asset, false));
                    if (asset.getVeteranSkill() != null && asset.hasVeteranProfile()) {
                        profiles.add(supportProfile(asset, true));
                    }
                    return new Reply(200, new SupportDetails(asset.getShortName(),
                          Objects.requireNonNullElse(supportArtwork(asset), "/catalog-sprite/" + id),
                          asset.getMovementDisplay(), asset.getRangeDisplay(), asset.getDamageDisplay(), asset.getDestroyCheck(),
                          asset.getThreshold(), asset.getSpecialsDisplay(), profiles));
                }
                return new Reply(200, Map.of("name", entity.getShortName(), "tons", entity.getWeight(),
                      "weapons", entity.getWeaponList().stream().map(weapon -> weapon.getName()).toList(),
                      "armor", entity.getTotalArmor(), "locations", locationStatus(entity, false),
                      "bv", entity.calculateBattleValue(true, true), "sprite", "/catalog-sprite/" + id));
            }
            if (route.equals("POST /api/setup/traits") || route.equals("POST /api/setup/bv") || route.equals("POST /api/setup/support-quote") || route.equals("POST /api/setup/start") || route.equals("POST /api/setup/return")
                  || route.equals("POST /api/server/connect") || route.equals("POST /api/server/disconnect")) {
                if (!"application/json".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Content-Type"))) {
                    return error(415, "Expected application/json.");
                }
                var body = exchange.getRequestBody().readNBytes(65537);
                if (body.length > 65536) return error(413, "Setup request is too large.");
                if (route.endsWith("/traits")) {
                    var unit = JSON.readValue(body, RosterUnit.class);
                    if (unit == null) return error(400, "Choose a unit.");
                    return new Reply(200, traitBindings(load(unit.id()), true, true).stream().map(TraitBinding::view).toList());
                }
                if (route.endsWith("/bv")) {
                    var unit = JSON.readValue(body, RosterUnit.class);
                    if (unit == null) return error(400, "Choose a unit.");
                    var entity = withSkills(unit);
                    return entity instanceof BattlefieldSupportAsset asset
                          ? new Reply(200, supportProfile(asset, asset.isVeteranCrew()))
                          : new Reply(200, Map.of("bv", entity.calculateBattleValue(true, false), "forms", startingForms(entity), "ejection", java.util.stream.Stream.ofNullable(ejection(entity)).toList(),
                                "flight", entity instanceof IAero aero && entity.isAero() ? List.of(entity.getAltitude(), aero.getCurrentVelocity(), 2 * entity.getWalkMP()) : List.of(), "c3", entity.hasC3M() ? "Master" : entity.hasC3S() ? "Slave" : "", "networkType", PeerSystem.of(entity) == null ? "" : PeerSystem.of(entity).label));
                }
                if (route.equals("POST /api/setup/support-quote")) {
                    var order = JSON.readValue(body, SupportQuoteOrder.class);
                    if (order == null) return error(400, "Add units to your force.");
                    var seat = seat(exchange);
                    if (seat != null) {
                        var settings = seat.room.settings;
                        order = new SupportQuoteOrder(order.units(), settings.bvLimit(), settings.bspLimit(), order.strikes(), order.hiddenAerospace());
                    }
                    return new Reply(200, quoteSupport(order));
                }
                if (route.equals("POST /api/setup/return")) return returnFromSolo();
                if (route.endsWith("/connect")) return connect(JSON.readValue(body, ServerConnection.class));
                if (route.endsWith("/disconnect")) return disconnect();
                return start(JSON.readValue(body, SetupOrder.class));
            }
            return error(404, "Unknown setup endpoint.");
        }

        private void handle(HttpExchange exchange) throws IOException {
            var active = game;
            var path = exchange.getRequestURI().getPath();
            var seat = seat(exchange);
            boolean matchRoute = path.startsWith("/api/matches/");
            boolean catalogRoute = path.startsWith("/api/catalog") || path.startsWith("/api/maps");
            boolean commsRoute = path.equals("/api/comms");
            boolean actionRoute = !commsRoute && !matchRoute && !catalogRoute && !path.startsWith("/api/setup/") && !path.startsWith("/api/server/");
            if (seat != null && seat.room.server != null && seat.client != null && actionRoute && !path.equals("/api/state")) {
                seat.client.handle(exchange);
                return;
            }
            if (seat == null && !invitesOnly && active != null && actionRoute) {
                active.handle(exchange);
                return;
            }
            try (exchange) {
                Reply reply;
                try {
                    if (recovering && !catalogRoute && seat == null) reply = error(503, "Recovering the saved match.");
                    else if (commsRoute) reply = sendComms(exchange, seat, seat == null ? (invitesOnly ? null : active) : seat.client);
                    else if (matchRoute) reply = roomRequest(exchange, path);
                    else if ((invitesOnly || seat != null) && (path.equals("/api/setup/start") || path.equals("/api/setup/return") || path.startsWith("/api/server/"))) {
                        reply = error(403, "Use the match lobby for this session.");
                    } else reply = request(exchange);
                } catch (com.fasterxml.jackson.core.JsonProcessingException invalid) {
                    reply = error(400, "Invalid request data.");
                } catch (IllegalArgumentException invalid) {
                    reply = error(400, invalid.getMessage());
                } catch (Exception failure) {
                    failure.printStackTrace();
                    reply = error(500, "MegaMek could not complete the setup request.");
                }
                var body = JSON.writeValueAsBytes(reply.body());
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.sendResponseHeaders(reply.status(), body.length);
                exchange.getResponseBody().write(body);
            }
        }

        private java.awt.Image unitSprite(Entity entity) throws Exception {
            String artwork = supportArtwork(entity);
            if (artwork != null) return javax.imageio.ImageIO.read(webRoot.resolve(artwork.substring(1)).toFile());
            if (entity instanceof BattlefieldSupportAsset asset && asset.getLinkedUnitId() != null) {
                var linked = MekSummaryCache.getInstance().getByUnitFileUUID(asset.getLinkedUnitId());
                if (linked != null) entity = new MekFileParser(linked.getSourceFile(), linked.getEntryName()).getEntity();
            }
            var entry = sprites.entryFor(entity, -1);
            // Custom PNGs are installed alongside the packaged atlases, outside MegaMek's atlas index.
            if (entry != null && entry.getImageFile().startsWith("clan-fox/")) {
                var folder = Path.of("data/images/units/clan-fox");
                var file = folder.resolve(entry.getImageFile().substring("clan-fox/".length())).normalize();
                if (file.startsWith(folder) && Files.isRegularFile(file)) {
                    var image = javax.imageio.ImageIO.read(file.toFile());
                    if (image != null) return image;
                }
            }
            return sprites.imageFor(entity);
        }

        private void sprite(HttpExchange exchange) throws IOException {
            try (exchange) {
                try {
                    String path = exchange.getRequestURI().getPath();
                    int id = Integer.parseInt(path.substring(path.lastIndexOf('/') + 1));
                    if (path.startsWith("/room-sprite/") || path.startsWith("/remote-sprite/")) {
                        var seat = seat(exchange);
                        var active = path.startsWith("/room-sprite/") ? seat == null ? null : seat.client
                              : invitesOnly || seat != null ? null : game;
                        var entity = new Entity[1];
                        var paint = new Camouflage[1];
                        if (active != null && (active.hosted || active.remoteAddress != null)) {
                            exchange.getResponseHeaders().set("Cache-Control", "private, no-store");
                            SwingUtilities.invokeAndWait(() -> {
                                if (active.isConnected() && active.snapshot != null
                                      && (active.snapshot.units().stream().anyMatch(unit -> unit.id() == id)
                                      || active.snapshot.deployments().stream().anyMatch(unit -> unit.id() == id))) {
                                    entity[0] = active.getGame().getEntity(id);
                                    if (entity[0] != null) paint[0] = entity[0].getCamouflageOrElseOwners().clone();
                                }
                            });
                        }
                        sendSprite(exchange, entity[0] == null ? null : unitSprite(entity[0]), paint[0]);
                    } else {
                        var paint = previewPaint(exchange.getRequestURI().getRawQuery());
                        sendSprite(exchange, unitSprite(load(id)), paint);
                    }
                } catch (Exception unavailable) {
                    exchange.sendResponseHeaders(404, -1);
                }
            }
        }
    }

    private static Board fixtureBoard(boolean grasslands) throws IOException {
        if (!grasslands) return Board.createEmptyBoard(9, 7);
        var mapFile = new File(Configuration.boardsDir(), GRASSLANDS + ".board");
        if (!mapFile.isFile()) throw new IOException("Missing map: " + mapFile);
        var board = new Board();
        board.load(mapFile);
        return board;
    }

    private static Coords practiceTarget(Board board, Entity unit, Set<Coords> occupied) {
        var preferred = new Coords(board.getWidth() / 2, board.getHeight() / 3);
        Coords closest = null;
        int distance = Integer.MAX_VALUE;
        for (int x = 0; x < board.getWidth(); x++) {
            for (int y = 0; y < board.getHeight(); y++) {
                var candidate = new Coords(x, y);
                int steps = preferred.distance(candidate);
                if (steps < distance && !occupied.contains(candidate) && !unit.isLocationProhibited(candidate)) {
                    closest = candidate;
                    distance = steps;
                }
            }
        }
        if (closest == null) throw new IllegalArgumentException("No legal ground hex for the range target.");
        return closest;
    }

    private static void setRuleset(megamek.common.game.Game game, boolean totalWarfare) {
        var rules = totalWarfare ? OptionsConstants.RULES_TW : OptionsConstants.RULES_CORE;
        game.getOptions().getOption(OptionsConstants.RULES_SYSTEM).setValue(rules);
        game.initializeRulesManager(rules);
    }

    private static BattlefieldSupportAsset trackedSupportFixture() {
        var asset = new BattlefieldSupportAsset();
        asset.setChassis("Test Tracked Asset");
        asset.setModel("Training");
        asset.setAssetType(BFSAssetType.VEHICLE);
        asset.setMovementMode(EntityMovementMode.TRACKED);
        asset.setMp(5);
        asset.setTmm(1);
        asset.setRange(new BFSRange(1, 2, 3));
        asset.setSkill(6);
        asset.setCost(10);
        asset.setDamage(new BFSDamage(3, 2));
        asset.setODestroyCheck(7);
        asset.setDestroyCheck(7);
        asset.setThreshold(5);
        return asset;
    }

    private static LiveGateway startGame(String scenario, String targetFile, SetupOrder setup, List<Entity> force, Board selectedBoard, List<RolledMek> opposition)
          throws Exception {
        boolean physicalFixture = "physical".equals(scenario);
        boolean roundFixture = "round".equals(scenario);
        boolean supportTerrainFixture = "bfs-ground".equals(scenario);
        boolean artilleryFixture = "bfs-artillery".equals(scenario);
        boolean supportFixture = supportTerrainFixture || artilleryFixture || "bfs-movement".equals(scenario);
        boolean mapFixture = "map".equals(scenario);
        boolean deploymentFixture = setup != null || mapFixture || supportFixture || "deployment".equals(scenario);
        int opponentId = setup != null ? force.size() + 1 : physicalFixture ? 2 : 3;
        var manager = new ManagedGame();
        var game = manager.getGame();
        setRuleset(game, setup != null && setup.totalWarfare());
        if (setup != null) applyOptionalRules(game, setup.optionalRules());
        if (setup != null && setup.victoryRules() != null) setup.victoryRules().apply(game);
        if (setup != null && setup.environment() != null) setup.environment().apply(game);
        game.getOptions().getOption(OptionsConstants.ADVANCED_COMBAT_TAC_OPS_CALLED_SHOTS).setValue(setup != null && setup.calledShots());
        var player = new Player(0, PLAYER);
        player.setGhost(true);
        player.setTeam(1);
        if (deploymentFixture) {
            player.setStartingPos(Board.START_S);
            player.setStartWidth(2);
        }
        boolean usePrincess = setup != null && setup.bot() != null && setup.bot().mode() != BotMode.RANGE;
        var opponent = new Player(1, usePrincess ? "Princess" : TARGET);
        if (usePrincess) opponent.setBot(true);
        opponent.setGhost(true);
        opponent.setTeam(2);
        game.addPlayer(opponent.getId(), opponent);
        game.addPlayer(player.getId(), player);
        var board = selectedBoard == null ? fixtureBoard(mapFixture) : selectedBoard;
        if (supportTerrainFixture) {
            board.getHex(5, 4).addTerrain(new megamek.common.units.Terrain(Terrains.WOODS, 1));
            board.getHex(6, 5).addTerrain(new megamek.common.units.Terrain(Terrains.WOODS, 2));
        }
        game.setBoard(board);
        manager.initializeBoardElevators();
        game.setRoundCount(deploymentFixture ? 0 : 1);
        var archive = new File("data/mekfiles/unit_files.zip");
        var occupied = new HashSet<Coords>();
        int total = opponentId - 1 + Math.max(1, opposition.size());
        for (int i = 0; i < total; i++) {
            var mek = supportFixture && i == 1 ? trackedSupportFixture()
                  : setup != null && i < force.size() ? force.get(i)
                  : !opposition.isEmpty() ? opposition.get(i - force.size()).unit() : new MekFileParser(archive, targetFile).getEntity();
            mek.setId(i + 1);
            boolean isTarget = i + 1 >= opponentId;
            mek.setOwner(isTarget ? opponent : player);
            if (setup != null && setup.victoryRules() != null && setup.victoryRules().commanders()) {
                mek.setCommander(i == 0 || i + 1 == opponentId);
            }
            var targetPosition = physicalFixture ? new Coords(3, 3) : roundFixture ? new Coords(3, 2)
                  : mapFixture ? new Coords(15, 5) : new Coords(4, 1);
            if (isTarget && selectedBoard != null) {
                mek.setGame(game);
                targetPosition = practiceTarget(board, mek, occupied);
                occupied.add(targetPosition);
            }
            if (!deploymentFixture || isTarget) {
                mek.setPosition(isTarget ? targetPosition : new Coords(3 + 2 * i, 4));
            }
            int facing = isTarget && (physicalFixture || !opposition.isEmpty()) ? 3 : 0;
            mek.setFacing(facing);
            mek.setSecondaryFacing(facing);
            mek.setDeployed(!deploymentFixture || isTarget);
            if (roundFixture && i == 0) {
                mek.heat = 8;
            }
            game.addEntity(mek);
            if (mek instanceof BattlefieldSupportAsset asset) manager.registerSupportAsset(asset);
        }
        if (setup != null) configurePeers(setup.units(), force);
        manager.calculatePlayerInitialCounts();
        game.setVictoryContext(new HashMap<>());
        game.createVictoryConditions();
        if (deploymentFixture) {
            game.setupDeployment();
        }
        game.setPhase(deploymentFixture ? GamePhase.DEPLOYMENT
              : physicalFixture ? GamePhase.PHYSICAL : GamePhase.MOVEMENT);
        game.setTurnVector(setup == null ? List.of(new GameTurn(0), new GameTurn(physicalFixture ? 1 : 0))
              : java.util.Collections.nCopies((int) force.stream().filter(unit -> unit.shouldDeploy(0)).count(), new GameTurn(0)));
        game.setTurnIndex(0, 0);
        var server = new Server(null, 0, manager, false, null, null, true);
        var gateway = new LiveGateway(server.getPort());
        gateway.localMatch = manager;
        var strikes = setup == null ? List.<SupportStrikeCard>of()
              : Objects.requireNonNullElse(setup.strikes(), List.<SupportStrikeCard>of());
        var artillery = strikes.stream().filter(SupportStrikeCard::isHostedArtillery).findFirst();
        artillery.ifPresent(card -> {
            manager.bombingBoard = board.getBoardId();
            manager.installArtillery(player.getId(), strikes, board, setup.layout());
        });
        var air = strikes.stream().filter(SupportStrikeCard::isAirStrikeOrBombing).findFirst();
        var cover = strikes.stream().filter(card -> card.kind == SupportStrikeKind.AIR_COVER).findFirst();
        if (coreUrbanBoard(manager, board) || supportFixture || artillery.isPresent() || air.isPresent() || cover.isPresent() || force != null && force.stream().anyMatch(unit -> unit instanceof BattlefieldSupportAsset || hasMountedTag(unit))) {
            gateway.supportManager = manager;
        }
        if (artilleryFixture) manager.configureArtillery(player.getId(), board.getBoardId(),
              BoardLocation.of(new Coords(4, 1), board.getBoardId()));
        air.ifPresent(card -> manager.configureAir(player.getId(), board.getBoardId(), card));
        cover.ifPresent(card -> manager.configureAirCover(player.getId(), opponent.getId(), card));
        if (setup != null) {
            for (int i = 0; i < setup.units().size(); i++) {
                gateway.catalogSprites.put(i + 1, setup.units().get(i).id());
            }
            for (int i = 0; i < opposition.size(); i++) {
                gateway.catalogSprites.put(opponentId + i, opposition.get(i).catalogId());
            }
        }
        if (!gateway.connect()) {
            throw new IOException("Cannot connect to the headless MegaMek server.");
        }
        var bot = setup == null ? null : setup.bot();
        megamek.client.Client dummy;
        if (usePrincess) {
            var princess = new PracticePrincess(server.getPort(), bot, bot.assisted() ? GatewayProvider.configured() : null);
            princess.startPrecognition();
            dummy = princess;
        } else dummy = new HeadlessClient(TARGET, "127.0.0.1", server.getPort()) {
            private final Set<String> orders = new HashSet<>();

            @Override
            protected void handlePacket(Packet packet) {
                super.handlePacket(packet);
                var turn = getMyTurn();
                var unit = getGame().getEntity(opponentId);
                var phase = getGame().getPhase();
                String key = getGame().getRoundCount() + ":" + phase.name();
                if (packet.command() == PacketCommand.PHASE_CHANGE && phase.isReport() && !phase.isVictory()
                      && getLocalPlayer() != null && orders.add(key)) {
                    sendDone(true);
                }
                // The previous phase's turn can still be visible until the server sends the new index.
                if (packet.command() == PacketCommand.TURN && isMyTurn() && turn != null && unit != null
                      && turn.isValidEntity(unit, getGame())) {
                    if ((phase.isFiring() || phase.isPhysical() || phase.isPreEndDeclarations() || phase.isOffboard() || phase == GamePhase.TARGETING) && orders.add(key)) {
                        sendAttackData(unit.getId(), new Vector<>());
                    } else if (phase.isMovement() && orders.add(key)) {
                        moveEntity(unit.getId(), new MovePath(getGame(), unit));
                    } else if ((phase == GamePhase.PREMOVEMENT || phase.isPreFiring()) && orders.add(key)) {
                        sendPrePhaseData(unit.getId());
                    }
                }
            }
        };
        try {
            if (!dummy.connect()) throw new IOException("Cannot connect the practice opponent.");
        } catch (Exception failure) {
            dummy.die();
            gateway.die();
            server.die();
            throw failure;
        }
        if (setup != null) {
            gateway.soloServer = server;
            gateway.soloBspLimit = setup.bspLimit();
            if (dummy instanceof PracticePrincess princess) gateway.soloPrincess = princess;
            else gateway.soloOpponent = (HeadlessClient) dummy;
        }
        return gateway;
    }

    record Sitrep(int round, int friendlyOnMap, int enemiesVisible, int contactsLost,
                  List<String> friendly, List<String> enemy, List<String> lastKnown, List<String> events, List<String> trends) {}

    // One tracker per client. No server entity, chat, report prose or unit name crosses this boundary.
    static final class TacticalMemory {
        private record Sighting(String tag, boolean friendly, int round, Coords position, int points,
                                int ammo, int heat, int facing, boolean visible, boolean removed) {}
        private record Change(int round, String tag, String kind, String text) {}
        private static final class Losses {
            int friendly, enemy;
        }
        private final NavigableMap<Integer, Losses> losses = new TreeMap<>();
        private final Map<Integer, Sighting> tracks = new LinkedHashMap<>();
        private final Deque<Change> events = new ArrayDeque<>();
        private int serial, round = -1, viewer = -1;
        private Sitrep current;

        synchronized void reset() {
            tracks.clear();
            events.clear();
            losses.clear();
            serial = 0;
            round = viewer = -1;
            current = null;
        }

        private void note(String tag, String kind, String text) {
            events.removeIf(e -> e.round() == round && e.tag().equals(tag) && e.kind().equals(kind));
            events.addFirst(new Change(round, tag, kind, "R" + round + " " + tag + " " + text));
            if (events.size() > 24) events.removeLast();
        }

        static boolean visible(Entity unit, Player player, boolean blind) {
            return unit.getOwner() != null && unit.getPosition() != null && unit.isDeployed()
                  && !unit.isHidden() && !unit.isSensorReturn(player)
                  && (!blind || unit.getOwnerId() == player.getId()
                        || unit.getWhoCanSee().stream().anyMatch(p -> p.getId() == player.getId()));
        }

        synchronized Sitrep observe(megamek.common.game.Game game, Player player) {
            int now = game.getRoundCount();
            if (viewer != player.getId() || now < round) reset();
            viewer = player.getId();
            round = now;
            losses.headMap(round - 2).clear();
            events.removeIf(e -> e.round() < round - 2);
            tracks.values().removeIf(t -> t.round() < round - 2 && (!t.visible() || t.removed()));
            boolean blind = game.getOptions().booleanOption(OptionsConstants.ADVANCED_DOUBLE_BLIND);
            var seen = new HashSet<Integer>();
            var friends = new ArrayList<String>();
            var contacts = new ArrayList<String>();
            var lost = new ArrayList<String>();
            int[] columns = new int[3];
            for (var u : game.getEntitiesVector()) {
                if (!visible(u, player, blind)) continue;
                boolean friendly = !u.getOwner().isEnemyOf(player);
                int id = u.getId();
                var prior = tracks.get(id);
                if (prior != null && prior.friendly() != friendly) prior = null;
                String tag = prior == null ? (friendly ? "F" : "E") + (++serial) : prior.tag();
                boolean own = u.getOwnerId() == viewer;
                int points = own || !blind ? u.getTotalArmor() + u.getTotalInternal() : -1;
                int ammo = own ? u.getAmmo().stream().mapToInt(a -> a.getUsableShotsLeft()).sum() : -1;
                var pos = u.getPosition();
                boolean destroyed = u.isDestroyed() || u.isDoomed();
                seen.add(id);
                if (prior != null && prior.removed()) continue;
                if (destroyed) note(tag, "end", "destroyed at " + pos.getBoardNum());
                else {
                    if (prior != null) {
                        if (!prior.visible()) note(tag, "contact", "reacquired at " + pos.getBoardNum());
                        else if (!prior.position().equals(pos)) {
                            note(tag, "move", "moved " + prior.position().getBoardNum() + " to " + pos.getBoardNum());
                        }
                        if (prior.visible() && points >= 0 && prior.points() > points) {
                            var tally = losses.computeIfAbsent(round, r -> new Losses());
                            if (friendly) tally.friendly += prior.points() - points;
                            else tally.enemy += prior.points() - points;
                            note(tag, "damage", "lost " + (prior.points() - points) + " armor / structure, " + points + " left");
                        }
                        if (own && prior.visible() && u.heat != prior.heat()) {
                            note(tag, "heat", "heat " + prior.heat() + " to " + u.heat);
                        }
                        if (prior.visible() && prior.position().equals(pos) && prior.facing() != u.getFacing()) {
                            note(tag, "turn", "turned to facing " + u.getFacing());
                        }
                        if (own && prior.ammo() > ammo) note(tag, "ammo", "ammo now " + ammo + " (was " + prior.ammo() + ")");
                    }
                    String row = tag + " at " + pos.getBoardNum() + " facing " + u.getFacing();
                    if (own) row += " armor " + u.getTotalArmor() + " internal " + u.getTotalInternal()
                          + " heat " + u.heat + " ammo " + ammo + (u.isProne() ? " prone" : "");
                    if (!friendly) {
                        var board = game.getBoard(u.getBoardId());
                        if (board != null && board.contains(pos)) columns[3 * pos.getX() / board.getWidth()]++;
                    }
                    (friendly ? friends : contacts).add(row);
                }
                tracks.put(id, new Sighting(tag, friendly, round, pos, points, ammo, own ? u.heat : -1,
                      u.getFacing(), !destroyed, destroyed));
            }
            for (var u : game.getOutOfGameEntitiesVector()) {
                var prior = tracks.get(u.getId());
                if (prior == null || prior.removed() || seen.contains(u.getId())
                      || blind && u.getOwnerId() != viewer) continue;
                String result = switch (u.getRemovalCondition()) {
                    case IEntityRemovalConditions.REMOVE_IN_RETREAT, IEntityRemovalConditions.REMOVE_PUSHED -> "withdrew";
                    case IEntityRemovalConditions.REMOVE_SALVAGEABLE, IEntityRemovalConditions.REMOVE_DEVASTATED -> "destroyed";
                    case IEntityRemovalConditions.REMOVE_CAPTURED -> "captured";
                    case IEntityRemovalConditions.REMOVE_EJECTED -> "abandoned";
                    default -> null;
                };
                if (result == null) continue;
                note(prior.tag(), "end", result);
                tracks.put(u.getId(), new Sighting(prior.tag(), prior.friendly(), round, prior.position(),
                      -1, -1, -1, -1, false, true));
            }
            for (var entry : tracks.entrySet()) {
                var t = entry.getValue();
                if (seen.contains(entry.getKey()) || t.removed()) continue;
                if (t.visible()) entry.setValue(new Sighting(t.tag(), t.friendly(), t.round(), t.position(),
                      -1, -1, -1, -1, false, false));
                if (!t.friendly()) lost.add(t.tag() + " last seen " + t.position().getBoardNum() + " R" + t.round());
            }
            var trends = new ArrayList<String>();
            if (!contacts.isEmpty()) trends.add("Visible enemies west / center / east: "
                  + columns[0] + " / " + columns[1] + " / " + columns[2]);
            losses.descendingMap().forEach((r, tally) -> trends.add("R" + r + " observed armor + structure lost: friendly "
                  + tally.friendly + (blind ? "" : ", enemy " + tally.enemy)));
            current = new Sitrep(round, friends.size(), contacts.size(), lost.size(), List.copyOf(friends),
                  List.copyOf(contacts), List.copyOf(lost), events.stream().map(Change::text).toList(), List.copyOf(trends));
            return current;
        }

        synchronized Sitrep snapshot() { return current; }

        static Sitrep compact(Sitrep s) throws IOException {
            for (int n = 8; n >= 0; n--) {
                var recap = new Sitrep(s.round(), s.friendlyOnMap(), s.enemiesVisible(), s.contactsLost(),
                      s.friendly().stream().limit(n / 2).toList(), s.enemy().stream().limit(Math.min(n, 6)).toList(),
                      s.lastKnown().stream().limit(n / 2).toList(), s.events().stream().limit(n).toList(), s.trends());
                if (JSON.writeValueAsBytes(recap).length <= 1600) return recap;
            }
            throw new IOException("Excessive tactical summary");
        }
    }

    enum BotMode { RANGE, STANDARD, ADVANCED, SHADOW }
    enum Doctrine { BALANCED, CAUTIOUS, AGGRESSIVE }
    record BotOptions(BotMode mode, Doctrine doctrine, int deadlineMs, int calls, int tokens, boolean consent, boolean commander) {
        BotOptions(BotMode mode, Doctrine doctrine, int deadlineMs, int calls, int tokens, boolean consent) {
            this(mode, doctrine, deadlineMs, calls, tokens, consent, false);
        }
        boolean assisted() { return mode == BotMode.ADVANCED || mode == BotMode.SHADOW; }
        boolean valid() {
            return mode != null && (!assisted() || consent && doctrine != null && deadlineMs >= 100
                  && deadlineMs <= 5000 && calls > 0 && calls <= 100 && tokens >= 1024 && tokens <= 250000);
        }
    }

    record InferenceReply(String content, int input, int output) {}
    interface ChoiceProvider {
        java.util.concurrent.CompletableFuture<InferenceReply> request(String summary, int timeoutMs);
    }

    record Candidate(String id, double utility, double expectedDamage, int x, int y, int facing,
                     int mp, int distance, boolean jump, int level, int woods) {}
    record Contact(boolean friendly, int x, int y, int facing) {}
    record UnitView(int x, int y, int facing, int armor, int structure, int heat, int shots,
                    int walk, int run, int jump, boolean prone) {}
    enum Intent { HOLD, ADVANCE, REGROUP, FLANK_LEFT, FLANK_RIGHT, PRESERVE_FORCE }
    record CommandBrief(String nonce, int round, Doctrine doctrine, Sitrep recap, List<Intent> intents) {}
    record Decision(String nonce, int round, int turn, String phase, Doctrine doctrine, UnitView active,
                    List<Contact> contacts, List<Candidate> candidates, String preferred, List<String> history, Sitrep recap, Intent intent) {}
    record BotStats(String status, int calls, int reserved, long input, long output, int fallbacks,
                    int disagreements, long lastMillis) {}

    static final class AdvancedSelector implements MovementSelector {
        static final int MAX_CHOICES = 12, MAX_INPUT = 8192, MAX_OUTPUT = 128;
        private final BotOptions options;
        private final ChoiceProvider provider;
        private final java.util.function.BooleanSupplier fresh;
        private final TacticalMemory memory = new TacticalMemory();
        private int commandRound = -1;
        private Intent intent;
        private final Deque<String> history = new ArrayDeque<>();
        private volatile java.util.concurrent.CompletableFuture<InferenceReply> pending;
        private volatile BotStats stats;
        private int calls, reserved, fallbacks, disagreements;
        private long input, output;

        AdvancedSelector(BotOptions options, ChoiceProvider provider, java.util.function.BooleanSupplier fresh) {
            if (!options.valid() || !options.assisted()) throw new IllegalArgumentException("Invalid bot settings");
            this.options = options;
            this.provider = provider;
            this.fresh = fresh;
            publish(provider == null ? "Standard fallback: provider unavailable" : "Ready", 0);
        }

        BotStats stats() { return stats; }
        void cancel() {
            var active = pending;
            if (active != null) active.cancel(true);
        }
        private void publish(String status, long millis) {
            stats = new BotStats(status, calls, reserved, input, output, fallbacks, disagreements, millis);
        }

        static Decision describe(Entity unit, Doctrine doctrine, Map<String, RankedPath> choices, List<String> history) {
            var game = unit.getGame();
            var pos = unit.getPosition();
            var self = new UnitView(pos.getX(), pos.getY(), unit.getFacing(), unit.getTotalArmor(),
                  unit.getTotalInternal(), unit.heat, unit.getAmmo().stream().mapToInt(a -> a.getUsableShotsLeft()).sum(),
                  unit.getWalkMP(), unit.getRunMP(), unit.getJumpMP(), unit.isProne());
            boolean blind = game.getOptions().booleanOption(OptionsConstants.ADVANCED_DOUBLE_BLIND);
            var contacts = game.getEntitiesVector().stream()
                  .filter(other -> other != unit && other.getBoardId() == unit.getBoardId()
                        && !other.isDestroyed() && !other.isDoomed() && TacticalMemory.visible(other, unit.getOwner(), blind))
                  .sorted(Comparator.comparingInt(other -> pos.distance(other.getPosition()))).limit(16)
                  .map(other -> new Contact(!other.isEnemyOf(unit), other.getPosition().getX(),
                        other.getPosition().getY(), other.getFacing())).toList();
            var candidates = new ArrayList<Candidate>();
            choices.forEach((id, ranked) -> {
                var path = ranked.getPath();
                var end = path.getFinalCoords();
                var hex = game.getBoard(path.getFinalBoardId()).getHex(end);
                candidates.add(new Candidate(id, ranked.getRank(), ranked.getExpectedDamage(), end.getX(),
                      end.getY(), path.getFinalFacing(), path.getMpUsed(), path.getHexesMoved(), path.isJumping(),
                      hex.getLevel(), Math.max(0, hex.terrainLevel(Terrains.WOODS))));
            });
            return new Decision(UUID.randomUUID().toString(), game.getRoundCount(), game.getTurnIndex(),
                  game.getPhase().name(), doctrine, self, contacts, List.copyOf(candidates), candidates.getFirst().id(), history, null, null);
        }

        static Map<String, RankedPath> shortlist(TreeSet<RankedPath> ranked, RankedPath preferred) {
            var choices = new LinkedHashMap<String, RankedPath>();
            choices.put("c0", preferred);
            var endpoints = new HashSet<Coords>();
            endpoints.add(preferred.getPath().getFinalCoords());
            for (boolean diverse : List.of(true, false)) {
                for (var choice : ranked) {
                    if (choices.size() == MAX_CHOICES) return choices;
                    var path = choice.getPath();
                    if (path.getEntity() != preferred.getPath().getEntity() || path.getFinalCoords() == null
                          || !path.isMoveLegal() || choices.containsValue(choice)
                          || diverse && !endpoints.add(path.getFinalCoords())) continue;
                    choices.put("c" + choices.size(), choice);
                }
            }
            return choices;
        }

        static String parse(String raw, Decision decision, Map<String, RankedPath> choices) throws IOException {
            String id = field(raw, decision.nonce(), "candidateId");
            if (!choices.containsKey(id)) throw new IOException();
            return id;
        }

        private static String field(String raw, String nonce, String name) throws IOException {
            if (raw == null || raw.length() > 512) throw new IOException();
            var root = JSON.reader().with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                  .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(raw);
            if (root == null || !root.isObject() || root.size() != 2 || !root.path(name).isTextual()
                  || !nonce.equals(root.path("nonce").textValue())) throw new IOException();
            return root.path(name).textValue();
        }

        private static int reservation(String json) {
            return json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length + 512 + MAX_OUTPUT;
        }

        private static final class Skip extends Exception {
            Skip(String reason) { super(reason); }
        }

        private String infer(String summary, long start) throws Exception {
            int cost = reservation(summary);
            if (calls >= options.calls()) throw new Skip("Request limit");
            if (cost > MAX_INPUT + MAX_OUTPUT || reserved + cost > options.tokens()) throw new Skip("Token limit");
            if (!fresh.getAsBoolean()) throw new Skip("Stale");
            long deadline = start + options.deadlineMs() * 1_000_000L;
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) throw new java.util.concurrent.TimeoutException();
            calls++;
            reserved += cost;
            pending = provider.request(summary, (int) Math.max(1, remaining / 1_000_000L));
            if (!fresh.getAsBoolean()) throw new Skip("Stale");
            var reply = pending.get(deadline - System.nanoTime(), java.util.concurrent.TimeUnit.NANOSECONDS);
            input = reply.input() < 0 || input < 0 ? -1 : input + reply.input();
            output = reply.output() < 0 || output < 0 ? -1 : output + reply.output();
            if (reply.input() > cost - MAX_OUTPUT || reply.output() > MAX_OUTPUT) {
                reserved = options.tokens();
                throw new Skip("Usage exceeded reservation");
            }
            if (System.nanoTime() > deadline) throw new java.util.concurrent.TimeoutException();
            if (!fresh.getAsBoolean()) throw new Skip("Stale");
            return reply.content();
        }

        private String movementJson(Decision d, Sitrep recap) throws IOException {
            return JSON.writeValueAsString(new Decision(d.nonce(), d.round(), d.turn(), d.phase(), d.doctrine(),
                  d.active(), d.contacts(), d.candidates(), d.preferred(), d.history(), recap, intent));
        }

        @Override public RankedPath choose(TreeSet<RankedPath> ranked, RankedPath preferred) {
            var unit = preferred.getPath().getEntity();
            if (!unit.isDeployed() || unit.getPosition() == null || !unit.getGame().getPhase().isMovement()
                  || !fresh.getAsBoolean()) return preferred;
            long start = System.nanoTime();
            String status = "Provider unavailable";
            try {
                if (provider == null || calls >= options.calls()) {
                    if (provider != null) status = "Request limit";
                    return preferred;
                }
                var choices = shortlist(ranked, preferred);
                if (choices.size() < 2 || !preferred.getPath().isMoveLegal()) {
                    status = "No alternative";
                    return preferred;
                }
                var decision = describe(unit, options.doctrine(), choices, List.copyOf(history));
                var recap = TacticalMemory.compact(memory.observe(unit.getGame(), unit.getOwner()));
                if (commandRound != decision.round()) {
                    intent = null;
                    if (options.commander() && calls + 2 <= options.calls()) {
                        var command = new CommandBrief(UUID.randomUUID().toString(), decision.round(),
                              options.doctrine(), recap, List.of(Intent.values()));
                        String brief = JSON.writeValueAsString(command);
                        // Leave room for the pilot, including the longest possible intent.
                        int pilot = reservation(movementJson(decision, recap)) + 16;
                        if (pilot <= MAX_INPUT + MAX_OUTPUT && reserved + reservation(brief) + pilot <= options.tokens()) {
                            commandRound = decision.round();
                            status = "Invalid commander response";
                            intent = Intent.valueOf(field(infer(brief, start), command.nonce(), "intent"));
                        }
                    }
                }
                status = "Invalid choice";
                String summary = movementJson(decision, recap);
                var chosen = choices.get(parse(infer(summary, start), decision, choices));
                if (!fresh.getAsBoolean() || !chosen.getPath().isMoveLegal()) { status = "Stale"; return preferred; }
                if (chosen != preferred) disagreements++;
                boolean shadow = options.mode() == BotMode.SHADOW;
                var selected = shadow ? preferred : chosen;
                if (history.size() >= 3) history.removeFirst();
                history.addLast(selected.getPath().getFinalCoords().getBoardNum());
                status = null;
                return selected;
            } catch (Skip skipped) {
                status = skipped.getMessage();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                status = "Cancelled";
            } catch (java.util.concurrent.TimeoutException timeout) {
                status = "Timeout";
            } catch (java.util.concurrent.CancellationException cancelled) {
                status = "Cancelled";
            } catch (java.util.concurrent.ExecutionException failure) {
                status = failure.getCause() instanceof RateLimited ? "Rate limited" : "Provider failure";
            } catch (Exception invalid) {
                // Never forward provider exceptions, response text, endpoints or credentials.
            } finally {
                cancel();
                pending = null;
                if (status != null) fallbacks++;
                publish(status != null ? "Standard fallback: " + status : options.mode().name(),
                      (System.nanoTime() - start) / 1_000_000);
            }
            return preferred;
        }
    }
    static final class RateLimited extends IOException {}

    // Deployment-owned allowlist of exactly one endpoint. No URL or key from browser input.
    static final class GatewayProvider implements ChoiceProvider {
        private final java.net.URI endpoint;
        private final String model;
        private final String key;
        private final java.net.http.HttpClient client;
        private static final String INSTRUCTION = "Choose exactly one listed movement candidate for this simulated game. "
              + "Use doctrine, intent, recent observations and tactical scores. Last known contacts are uncertain. "
              + "Recap hexes are one-based column/row, candidate x/y are zero-based. Return only JSON with nonce and candidateId.";
        private static final String COMMAND_INSTRUCTION = "Choose one listed intent for this round of the simulated match. "
              + "Use the doctrine and observed force history. Last known contacts are uncertain. "
              + "Return only JSON with the supplied nonce and intent.";

        static GatewayProvider configured() {
            if (!Boolean.parseBoolean(System.getenv("TTC_PRINCESS_ENABLED"))
                  || Boolean.parseBoolean(System.getenv("MEGAMEK_INVITES_ONLY"))) return null;
            try {
                String file = System.getenv("TTC_PRINCESS_KEY_FILE");
                String key = file == null || file.isBlank() ? "" : Files.readString(Path.of(file)).strip();
                if (file != null && !file.isBlank() && key.isEmpty()) return null;
                return new GatewayProvider(System.getenv("TTC_PRINCESS_ENDPOINT"), System.getenv("TTC_PRINCESS_MODEL"), key);
            } catch (Exception invalid) { return null; }
        }

        GatewayProvider(String url, String model, String key) {
            endpoint = java.net.URI.create(url);
            if (endpoint.getHost() == null) throw new IllegalArgumentException("Invalid inference endpoint");
            boolean local = Set.of("localhost", "127.0.0.1", "[::1]").contains(endpoint.getHost());
            if (endpoint.getUserInfo() != null || endpoint.getQuery() != null || endpoint.getFragment() != null
                  || !endpoint.getPath().endsWith("/chat/completions") || !model.matches("[a-zA-Z0-9_./:-]{1,100}")
                  || !(local && key.isEmpty() && "http".equals(endpoint.getScheme())
                        || "https".equals(endpoint.getScheme()) && !key.isBlank())) {
                throw new IllegalArgumentException("Invalid inference deployment settings");
            }
            this.model = model;
            this.key = key;
            client = java.net.http.HttpClient.newBuilder().followRedirects(java.net.http.HttpClient.Redirect.NEVER)
                  .connectTimeout(java.time.Duration.ofSeconds(3)).build();
        }

        @Override public java.util.concurrent.CompletableFuture<InferenceReply> request(String summary, int deadline) {
            var result = new java.util.concurrent.CompletableFuture<InferenceReply>();
            var worker = Thread.startVirtualThread(() -> {
                try {
                    var body = JSON.writeValueAsBytes(Map.of("model", model, "max_completion_tokens", AdvancedSelector.MAX_OUTPUT,
                          "messages", List.of(Map.of("role", "system", "content",
                                JSON.readTree(summary).has("intents") ? COMMAND_INSTRUCTION : INSTRUCTION),
                                Map.of("role", "user", "content", summary))));
                    var request = java.net.http.HttpRequest.newBuilder(endpoint)
                          .timeout(java.time.Duration.ofMillis(deadline)).header("Content-Type", "application/json")
                          .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(body));
                    if (!key.isEmpty()) request.header("Authorization", "Bearer " + key);
                    var response = client.send(request.build(), java.net.http.HttpResponse.BodyHandlers.ofInputStream());
                    try (var stream = response.body()) {
                        if (response.statusCode() == 429) throw new RateLimited();
                        if (response.statusCode() != 200) throw new IOException();
                        var bytes = stream.readNBytes(16385);
                        if (bytes.length > 16384) throw new IOException();
                        var data = JSON.readTree(bytes);
                        var usage = data.path("usage");
                        result.complete(new InferenceReply(data.path("choices").path(0).path("message").path("content").textValue(),
                              usage.path("prompt_tokens").asInt(-1), usage.path("completion_tokens").asInt(-1)));
                    }
                } catch (Exception failure) {
                    result.completeExceptionally(failure instanceof RateLimited ? failure : new IOException());
                }
            });
            result.whenComplete((reply, error) -> { if (result.isCancelled()) worker.interrupt(); });
            return result;
        }
    }

    // Use the native evaluation, ordering, per-bot caches and postprocessing unchanged.
    interface MovementSelector {
        RankedPath choose(TreeSet<RankedPath> ranked, RankedPath preferred);
    }

    static final MovementSelector STANDARD = (ranked, preferred) -> preferred;

    static final class MovementOptimizer extends BasicPathRanker {
        private final MovementSelector selector;

        MovementOptimizer(Princess owner, MovementSelector selector) {
            super(owner);
            this.selector = selector;
        }

        @Override public RankedPath getBestPath(TreeSet<RankedPath> ranked) {
            var preferred = super.getBestPath(ranked);
            if (preferred == null || ranked.size() == 1) return preferred;
            return selector.choose(ranked, preferred);
        }
    }

    static class PracticePrincess extends Princess {
        private final MovementSelector selector;
        private final java.util.concurrent.atomic.AtomicLong revision = new java.util.concurrent.atomic.AtomicLong();
        private volatile boolean closed;
        private Entity active;
        private long evaluating;
        private boolean recalculating;

        PracticePrincess(int port, MovementSelector selector) {
            super("Princess", "127.0.0.1", port);
            this.selector = selector;
        }

        PracticePrincess(int port, BotOptions options, ChoiceProvider provider) {
            super("Princess", "127.0.0.1", port);
            selector = options.assisted() ? new AdvancedSelector(options, provider, this::current) : STANDARD;
        }

        private boolean current() {
            return !closed && !recalculating && evaluating == revision.get() && isConnected()
                  && active != null && getGame().getEntity(active.getId()) == active
                  && active.getOwnerId() == getLocalPlayerNumber() && getGame().getPhase().isMovement()
                  && isMyTurn() && getMyTurn() != null && getMyTurn().isValidEntity(active, getGame());
        }

        @Override protected void handlePacket(Packet packet) {
            if (selector instanceof AdvancedSelector advanced) {
                switch (packet.command()) {
                    case TURN, PHASE_CHANGE, ENTITY_UPDATE, ENTITY_REMOVE, ENTITY_ADD, CHANGE_HEX,
                          CHANGE_HEXES, END_OF_GAME, ROUND_UPDATE, ENTITY_MULTI_UPDATE,
                          ENTITY_VISIBILITY_INDICATOR, SENDING_BOARD, SENDING_ENTITIES, SENDING_TURNS,
                          BLDG_ADD, BLDG_REMOVE, BLDG_UPDATE, BLDG_COLLAPSE, BLDG_EXPLODE -> {
                        revision.incrementAndGet();
                        advanced.cancel();
                    }
                    default -> { }
                }
            }
            super.handlePacket(packet);
            if (selector instanceof AdvancedSelector advanced && getLocalPlayer() != null
                  && !getGame().getPhase().isLounge() && packet.command() != PacketCommand.CHAT) {
                advanced.memory.observe(getGame(), getLocalPlayer());
            }
        }

        @Override protected MovePath continueMovementFor(Entity unit) {
            if (selector == STANDARD || !unit.isDeployed()) return super.continueMovementFor(unit);
            active = unit;
            evaluating = revision.get();
            try {
                var path = super.continueMovementFor(unit);
                if (current()) return path;
                var latest = getGame().getEntity(unit.getId());
                if (closed || !isConnected() || !isMyTurn() || !getGame().getPhase().isMovement()
                      || latest == null || getMyTurn() == null || !getMyTurn().isValidEntity(latest, getGame())) return null;
                recalculating = true;
                long retryRevision = revision.get();
                var stock = super.continueMovementFor(latest);
                return !closed && revision.get() == retryRevision && isConnected() && isMyTurn()
                      && getGame().getPhase().isMovement() ? stock : null;
            } finally {
                active = null;
                recalculating = false;
            }
        }

        @Override public void die() {
            closed = true;
            if (selector instanceof AdvancedSelector advanced) {
                advanced.cancel();
                if (advanced.provider instanceof GatewayProvider gateway) gateway.client.shutdownNow();
            }
            super.die();
        }

        @Override public void initializePathRankers() {
            super.initializePathRankers();
            registerPathRanker(PathRankerType.Basic, new MovementOptimizer(this, selector));
        }
    }

    public static void main(String[] args) throws Exception {
        String scenario = System.getenv("MEGAMEK_SCENARIO");
        var http = HttpServer.create(new InetSocketAddress(8080), 0);
        if ("setup".equals(scenario)) {
            var catalog = new Catalog(args[1], Path.of(args[0]));
            var pool = new SoloPool(catalog.invitesOnly);
            http.createContext("/api/", exchange -> pool.route(catalog, exchange));
            http.createContext("/catalog-sprite/", catalog::sprite);
            http.createContext("/remote-sprite/", catalog::sprite);
            http.createContext("/room-sprite/", catalog::sprite);
            http.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        } else {
            var gateway = startGame(scenario, args[1], null, List.of(), null, List.of());
            http.createContext("/api/", gateway::handle);
        }
        var atlas = javax.imageio.ImageIO.read(new File("data/images/units/meks/meks_atlas.png"));
        var sprite = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(atlas.getSubimage(504, 24840, 84, 72), "png", sprite);
        byte[] png = sprite.toByteArray();
        http.createContext("/wolverine.png", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Content-Type", "image/png");
                exchange.sendResponseHeaders(200, png.length);
                exchange.getResponseBody().write(png);
            }
        });
        serveTerrainSprite(http, "light", "lf0.gif");
        serveTerrainSprite(http, "heavy", "hf0.gif");
        serveTerrainSprite(http, "ultra", "uhf.gif");
        var webDirectory = Path.of(args[0]).toAbsolutePath();
        serveMenuMusic(http, webDirectory);
        http.createContext("/", SimpleFileServer.createFileHandler(webDirectory));
        http.start();
    }

    // Safari probes media with a small byte range before requesting the track.
    private static void serveMenuMusic(HttpServer http, Path root) throws IOException {
        String url = "/assets/TTC-Fox-Cadence.mp3";
        Path track = root.resolve(url.substring(1));
        if (!Files.isRegularFile(track)) return;
        byte[] audio = Files.readAllBytes(track);
        http.createContext(url, exchange -> {
            try (exchange) {
                if (!url.equals(exchange.getRequestURI().getPath())) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                var headers = exchange.getResponseHeaders();
                headers.set("Content-Type", "audio/mpeg");
                headers.set("Accept-Ranges", "bytes");
                int length = audio.length;
                if ("HEAD".equals(exchange.getRequestMethod())) {
                    headers.set("Content-Length", String.valueOf(length));
                    exchange.sendResponseHeaders(200, -1);
                    return;
                }
                if (!"GET".equals(exchange.getRequestMethod())) {
                    headers.set("Allow", "GET, HEAD");
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }
                int start = 0;
                int end = length - 1;
                String range = exchange.getRequestHeaders().getFirst("Range");
                boolean partial = range != null && range.matches("bytes=([0-9]+-[0-9]*|-[0-9]+)");
                if (partial) {
                    String[] parts = range.substring(6).split("-", 2);
                    try {
                        if (parts[0].isEmpty()) {
                            start = Math.max(0, length - Integer.parseInt(parts[1]));
                        } else {
                            start = Integer.parseInt(parts[0]);
                            if (!parts[1].isEmpty()) end = (int) Math.min(end, Long.parseLong(parts[1]));
                        }
                    } catch (NumberFormatException invalidRange) {
                        start = length;
                    }
                    if (start > end) {
                        headers.set("Content-Range", "bytes */" + length);
                        exchange.sendResponseHeaders(416, -1);
                        return;
                    }
                    headers.set("Content-Range", "bytes " + start + "-" + end + "/" + length);
                }
                exchange.sendResponseHeaders(partial ? 206 : 200, end - start + 1);
                exchange.getResponseBody().write(audio, start, end - start + 1);
            }
        });
    }

    private static void serveTerrainSprite(HttpServer http, String density, String file) throws IOException {
        var source = ImageUtil.loadImageFromFile("data/images/hexes/boring/" + file);
        http.createContext("/terrain/woods-" + density + ".png", exchange -> {
            try (exchange) {
                sendSprite(exchange, source);
            }
        });
    }

    private static void sendSprite(HttpExchange exchange, java.awt.Image source) throws IOException {
        sendSprite(exchange, source, null);
    }

    private static void sendSprite(HttpExchange exchange, java.awt.Image source, Camouflage paint) throws IOException {
        if (source == null) {
            exchange.sendResponseHeaders(404, -1);
            return;
        }
        var icon = new javax.swing.ImageIcon(source);
        var image = new java.awt.image.BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
              java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try {
            graphics.drawImage(icon.getImage(), 0, 0, null);
        } finally {
            graphics.dispose();
        }
        paintSprite(image, paint);
        var output = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", output);
        byte[] sprite = output.toByteArray();
        exchange.getResponseHeaders().set("Content-Type", "image/png");
        exchange.sendResponseHeaders(200, sprite.length);
        exchange.getResponseBody().write(sprite);
    }
}
