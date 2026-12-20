package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import com.mrgregles.bsp_mobile.network.HudPacket;
import com.mrgregles.bsp_mobile.network.MobileNetwork;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;

/**
 * The Helm HUD's figures (MB-19e, C1, DS46 Look A; D135): sent to the player at a helm four times a second while they
 * sit there, and shown in the bottom-left corner. The BUS line reads the fuel tanks until the energy bus exists (as the
 * HELM tab's FUEL line, D131), the FE line the burn; with a bus machine aboard or charge in the bus they read the
 * energy bus instead (MB-60b, D327): its fill and minutes at this draw, and FE a tick in and out. Lift is the lift aboard against the weight; speed, climb and the
 * height above the ground; the stress bar is the strain drawn so that harm starts at three quarters of it. Warnings
 * are bits, worked out here so the rules are the server's. Server thread.
 */
public final class HelmHud {
    /** Warning bits, in the order they stack upward from the panel. */
    public static final int LOW_FUEL = 1, OUT_OF_FUEL = 2, TOO_HEAVY = 4, UNBALANCED_LEFT = 8, UNBALANCED_RIGHT = 16, OVERSTRESS = 32, ROUGH_AIR = 64;
    /** Ticks between packets. */
    public static final int EVERY = 5;
    /** Lift centre this far (blocks) from the centre of mass across: unbalanced (the HELM tab's gold line too). */
    public static final double UNBALANCED = 1.5;
    /** Below this share of the tanks, or this many minutes at this burn: low fuel. */
    public static final double LOW_SHARE = 0.25, LOW_MINUTES = 2;

    /**
     * The figures: {@code fill} of the tanks (-1 none needed), {@code minutes} left at this burn (-1 not burning),
     * {@code burn} a second (worth), {@code starved} parts without fuel; {@code lift} the lift against the weight (-1
     * no lift aboard); {@code speed} and {@code climb} blocks a second; {@code ground} blocks above it (-1 unknown);
     * {@code strain} (past 1 the hull is hurt); {@code rough} the air, 0 to 1; {@code side} where the lift's centre
     * stands from the centre of mass, blocks to the left of the helm's facing (negative: right). The energy bus
     * (MB-60b): {@code busFill} its charge against its size (-1 not shown: no machine aboard and no charge),
     * {@code busMinutes} left at this draw (-1 not drawing), {@code feIn} and {@code feOut} FE a tick.
     */
    public record Figures(double fill, double minutes, double burn, int starved, double lift, double speed, double climb,
                          double ground, double strain, double rough, double side, double busFill, double busMinutes, double feIn, double feOut) {
        /** The figures without the bus. */
        public Figures(double fill, double minutes, double burn, int starved, double lift, double speed, double climb,
                       double ground, double strain, double rough, double side) {
            this(fill, minutes, burn, starved, lift, speed, climb, ground, strain, rough, side, -1, -1, 0, 0);
        }

        /** These figures with the bus's. */
        public Figures withBus(double fill, double minutes, double in, double out) {
            return new Figures(this.fill, this.minutes, burn, starved, lift, speed, climb, ground, strain, rough, side, fill, minutes, in, out);
        }
    }

    /** Below a quarter, or under two minutes at this burn. */
    private static boolean low(double fill, double minutes) {
        return fill < LOW_SHARE || (minutes >= 0 && minutes < LOW_MINUTES);
    }

    private HelmHud() {}

    /** The warnings for these figures. */
    public static int warnings(Figures f) {
        int w = 0;
        if (f.busFill() >= 0) {
            // the bus shown (MB-60b): engines fall back on their tanks, so low only when both are
            if (f.starved() > 0) {
                w |= OUT_OF_FUEL;
            } else if (low(f.busFill(), f.busMinutes()) && (f.fill() < 0 || low(f.fill(), f.minutes()))) {
                w |= LOW_FUEL;
            }
        } else if (f.starved() > 0 || (f.fill() == 0 && f.burn() > 0)) {
            w |= OUT_OF_FUEL;
        } else if (f.fill() >= 0 && (f.fill() < LOW_SHARE || (f.minutes() >= 0 && f.minutes() < LOW_MINUTES))) {
            w |= LOW_FUEL;
        }
        if (f.lift() >= 0 && f.lift() < 1) {
            w |= TOO_HEAVY;
        }
        if (Math.abs(f.side()) >= UNBALANCED) {
            w |= f.side() > 0 ? UNBALANCED_RIGHT : UNBALANCED_LEFT; // the lift to the left: the right side hangs
        }
        if (f.strain() >= Stress.WARN) {
            w |= OVERSTRESS;
        }
        if (f.rough() >= 0.05) {
            w |= ROUGH_AIR;
        }
        return w;
    }

    /** The stress bar's share for a strain: harm (strain 1) at three quarters of the bar. */
    public static double stressBar(double strain) {
        return Math.max(0, Math.min(1, strain * 0.75));
    }

    /** The figures for a construct driven from a helm facing {@code facing}. */
    public static Figures of(ServerLevel level, ValkyrienSkiesBridge.Construct c, ConstructCache.Entry e, Direction facing) {
        long id = c.id();
        double fill = -1, minutes = -1, burn = 0;
        double busFill = -1, busMinutes = -1, feIn = 0, feOut = 0;
        int starved = 0;
        List<Drive.Part> parts = e.parts().thrusters();
        if (MobileConfig.fuelRequired()) {
            boolean any = false;
            for (int i = 0; i < parts.size(); i++) {
                if (Fuel.rateOf(id, i, parts.get(i), level) > 0) {
                    any = true;
                    if (Fuel.dry(id, i)) {
                        starved++;
                    }
                }
            }
            if (any) {
                double[] s = Fuel.state(id);
                burn = s[1];
                minutes = burn > 0 ? s[0] / burn / 60 : -1;
                fill = Math.max(0, HelmTable.fill(level, e.fuel()));
                // the energy bus, where a machine is aboard or charge is left in it (MB-60b, D327)
                java.util.Optional<MobileCoreBlockEntity> core = ConstructCache.knownCore(level, id);
                if (core.isPresent() && EnergyBus.shown(level, e, core.get())) {
                    double[] flow = EnergyBus.flow(id);
                    busFill = EnergyBus.fill(core.get());
                    busMinutes = EnergyBus.minutes(id, core.get());
                    feIn = flow[0];
                    feOut = flow[1];
                }
            }
        }
        ValkyrienSkiesBridge.Air air = ValkyrienSkiesBridge.air(level);
        double rho = Drive.airDensity(c.positionInWorld().y, air.seaLevel(), air.maxY());
        double liftN = e.parts().lift(rho);
        double weightN = c.mass() * air.gravity();
        double lift = liftN <= 0 || weightN <= 0 ? -1 : liftN / weightN;
        Vec3 v = ValkyrienSkiesBridge.velocity(level.getServer(), id);
        Ground.Reading g = Ground.of(level, id);
        double ground = Double.isNaN(g.below()) ? -1 : Math.max(0, c.positionInWorld().y - g.below());
        double side = 0;
        double[] at = e.parts().liftCentre(rho);
        if (c.massCentre() != null && !Double.isNaN(at[0])) {
            Direction left = facing.getCounterClockWise();
            side = (at[0] - c.massCentre().x) * left.getStepX() + (at[1] - c.massCentre().z) * left.getStepZ();
        }
        return new Figures(fill, minutes, burn, starved, lift, c.speed(), v.y, ground, Stress.strainOf(id), Turbulence.level(), side)
                .withBus(busFill, busMinutes, feIn, feOut);
    }

    /** Sends the figures to the driver every {@link #EVERY} ticks (the commanding helm's tick calls it). */
    public static void send(ServerLevel level, ServerPlayer driver, ValkyrienSkiesBridge.Construct c, ConstructCache.Entry e, Direction facing) {
        if (level.getGameTime() % EVERY != 0) {
            return;
        }
        Figures f = of(level, c, e, facing);
        MobileNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> driver), HudPacket.of(f, warnings(f)));
    }
}
