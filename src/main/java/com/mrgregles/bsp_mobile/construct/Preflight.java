package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/**
 * The pre-flight check (MB-19d, C3, DS48 Look B; D133, D134): what the core's screen lists when MAKE LIVE is pressed,
 * every check with whether it passes and the figures its hint needs. None of them stops a construct going live; a red
 * one says it will fall or stand still, a gold one that something aboard is wasted.
 * <ul>
 *   <li>{@link Check#LIFT} (red): the lift aboard holds less than the weight; {@code a} the share it holds, in percent.</li>
 *   <li>{@link Check#CANCEL} (gold): parts on one dye channel push opposite ways, so they cancel; {@code a} how many
 *   parts, {@code b} the channel. Parts on the helm's keys are meant to face both ways (forward and reverse).</li>
 *   <li>{@link Check#TANK} (gold): {@code a} fuel tanks joined by no line to a part that burns, {@code b} parts that
 *   burn joined to no tank. Only when the server asks for fuel.</li>
 *   <li>{@link Check#FUEL} (red): parts aboard burn fuel and the tanks hold none (the energy bus's check, until the bus
 *   exists). Only when the server asks for fuel.</li>
 * </ul>
 * <ul>
 *   <li>{@link Check#DISC} (red; MB-20b, DR9): {@code a} propellers whose disc a block of the construct stands in,
 *   {@code b} propellers with no engine to turn them; neither turns.</li>
 * </ul>
 * Too many wheels for the tier waits for a wheel cap. Server thread.
 */
public final class Preflight {
    public enum Check {
        LIFT(true), CANCEL(false), TANK(false), FUEL(true), DISC(true);

        private final boolean red;

        Check(boolean red) {
            this.red = red;
        }

        /** True when failing it means the construct falls or stands still. */
        public boolean red() {
            return red;
        }
    }

    public record Result(Check check, boolean ok, int a, int b) {}

    private Preflight() {}

    /**
     * The checks for a construct with these {@code parts} and fuel {@code nets}, whose lift holds {@code liftTonnes}
     * against its weight of {@code massTonnes}, in {@link Check} order.
     */
    public static List<Result> run(ServerLevel level, Parts parts, Fuel.Networks nets, double liftTonnes, double massTonnes) {
        List<Result> out = new ArrayList<>();
        boolean short_ = liftTonnes > 0 && massTonnes > 0 && liftTonnes < massTonnes;
        out.add(new Result(Check.LIFT, !short_, short_ ? (int) Math.floor(100 * liftTonnes / massTonnes) : 0, 0));
        // parts on one dye channel facing opposite ways
        int worst = 0, worstChannel = -1;
        List<Drive.Part> push = parts.thrusters();
        for (int ch = 0; ch < 16; ch++) {
            int opposed = 0;
            boolean[] counted = new boolean[push.size()];
            for (int i = 0; i < push.size(); i++) {
                Drive.Part p = push.get(i);
                if (p.channel() != ch || p.worldUp() || !pushes(p)) {
                    continue;
                }
                for (int j = i + 1; j < push.size(); j++) {
                    Drive.Part q = push.get(j);
                    if (q.channel() == ch && !q.worldUp() && pushes(q) && p.dx() * q.dx() + p.dy() * q.dy() + p.dz() * q.dz() < -0.7) {
                        if (!counted[i]) {
                            counted[i] = true;
                            opposed++;
                        }
                        if (!counted[j]) {
                            counted[j] = true;
                            opposed++;
                        }
                    }
                }
            }
            if (opposed > worst) {
                worst = opposed;
                worstChannel = ch;
            }
        }
        out.add(new Result(Check.CANCEL, worst == 0, worst, Math.max(0, worstChannel)));
        // fuel lines and fuel
        int lonelyTanks = 0, dryParts = 0;
        boolean burners = false;
        double energy = 0;
        if (MobileConfig.fuelRequired()) {
            boolean[] fed = new boolean[nets.tanks().size()];
            for (int i = 0; i < push.size(); i++) {
                if (Fuel.rate(push.get(i), level) <= 0) {
                    continue;
                }
                burners = true;
                int net = i < nets.partNet().length ? nets.partNet()[i] : -1;
                if (net >= 0 && net < fed.length) {
                    fed[net] = true;
                } else {
                    dryParts++;
                }
            }
            for (int k = 0; k < nets.tanks().size(); k++) {
                for (long t : nets.tanks().get(k)) {
                    if (level.getBlockEntity(BlockPos.of(t)) instanceof FuelTankBlockEntity tank) {
                        energy += tank.energy();
                        if (!fed[k]) {
                            lonelyTanks++;
                        }
                    }
                }
            }
        }
        out.add(new Result(Check.TANK, lonelyTanks == 0 && dryParts == 0, lonelyTanks, dryParts));
        out.add(new Result(Check.FUEL, !burners || energy > 0, 0, 0));
        int blocked = 0, unturned = 0;
        java.util.Set<BlockPos> wheelsSeen = new java.util.HashSet<>();
        for (Drive.Part p : push) {
            if (p.block() == 0) {
                continue;
            }
            BlockPos at = BlockPos.of(p.block());
            net.minecraft.world.level.block.state.BlockState s = level.getBlockState(at);
            if ((p.kind() == Drive.Kind.PROPELLER || p.kind() == Drive.Kind.MARINE) && s.getBlock() instanceof AirPropellerBlock prop) {
                if (AirPropellerBlock.driver(level, at, s) == null) {
                    unturned++;
                } else if (!prop.clear(level, at, s)) {
                    blocked++;
                } else if (p.force() <= 0) {
                    unturned++; // its engine turns another propulsor (D162)
                }
            } else if (p.kind() == Drive.Kind.ROTOR && s.getBlock() instanceof LiftRotorBlock) {
                if (LiftRotorBlock.engine(level, at, s).isEmpty()) {
                    unturned++;
                } else if (!LiftRotorBlock.clear(level, at, s)) {
                    blocked++;
                } else if (p.force() <= 0) {
                    unturned++; // its engine turns another propulsor (D162)
                }
            } else if (p.kind() == Drive.Kind.PADDLEWHEEL && s.getBlock() instanceof PaddlewheelBlock wheel) {
                // a wheel counts once: unturned, or blocked when any of its tiles' discs is
                List<BlockPos> box = Grown.box(level, at);
                if (!wheelsSeen.add(box.stream().min(java.util.Comparator.comparingLong(BlockPos::asLong)).orElse(at))) {
                    continue;
                }
                if (PaddlewheelBlock.engine(level, at).isEmpty()) {
                    unturned++;
                } else if (box.stream().anyMatch(c -> !wheel.clear(level, c, level.getBlockState(c)))) {
                    blocked++;
                } else if (p.force() <= 0) {
                    unturned++; // its engine turns another propulsor (D162)
                }
            }
        }
        out.add(new Result(Check.DISC, blocked == 0 && unturned == 0, blocked, unturned));
        return out;
    }

    /** Engines and jets push; balloons, pontoons, wheels and tracks are left to their own rules. */
    private static boolean pushes(Drive.Part p) {
        return p.kind() == Drive.Kind.ENGINE || p.kind() == Drive.Kind.JET || p.kind() == Drive.Kind.PROPELLER || p.kind() == Drive.Kind.PADDLEWHEEL
                || p.kind() == Drive.Kind.MARINE || p.kind() == Drive.Kind.ROTOR;
    }
}
