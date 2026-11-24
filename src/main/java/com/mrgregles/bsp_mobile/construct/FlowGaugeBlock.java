package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.compat.ValkyrienSkiesBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Locale;

/**
 * The Flow Gauge (MB-20a, DR15, D118; DS39's dial, a stand-in look until the hand-over: D142): a fuel line that reports
 * the flow through its network. A comparator beside it reads 0 to 15, the flow against what the network's engines and
 * jets draw at full throttle; right-click it with an empty hand for the figure in millibuckets a second. Read from the
 * last second's fuel bill ({@link Fuel#flow}); nothing flows off a construct or while it is parked.
 */
public class FlowGaugeBlock extends FuelLineBlock {
    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level instanceof ServerLevel sl ? signal(reading(sl, pos)) : 0;
    }

    /** The comparator's 0 to 15 for a reading: any flow at all is at least 1. */
    public static int signal(Fuel.Flow f) {
        if (f.full() <= 0 || f.now() <= 0) {
            return 0;
        }
        return Math.max(1, Math.min(15, (int) Math.round(15 * f.now() / f.full())));
    }

    /** The flow through the network this gauge stands in, or none off a construct. */
    public static Fuel.Flow reading(ServerLevel level, BlockPos pos) {
        return ValkyrienSkiesBridge.constructAt(level, pos).map(c -> Fuel.flowAt(level, c.id(), pos)).orElse(Fuel.Flow.NONE);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel sl) {
            Fuel.Flow f = reading(sl, pos);
            player.displayClientMessage(Component.translatable("message.bsp_mobile.gauge.flow", String.format(Locale.ROOT, "%.1f", f.millibuckets()),
                    f.full() > 0 ? Math.round(100 * f.now() / f.full()) : 0), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
