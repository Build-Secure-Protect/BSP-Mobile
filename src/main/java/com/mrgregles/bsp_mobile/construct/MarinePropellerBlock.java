package com.mrgregles.bsp_mobile.construct;

import com.mrgregles.bsp_mobile.MobileConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Marine Propeller (MB-20d, DS30; D110, DR9; a stand-in look until the hand-over: D142): an Air Propeller's rules
 * under water. A screw 1 block across, or the Large's disc 3 across; turned by a Mobile Engine it touches, which pushes
 * nothing of its own; full thrust with an engine of 1 (screw) or 2 (Large) tiles. It pushes only by how deep its hub
 * lies in the world's water (the bite, as a paddlewheel's), not thinning with the air. Its look, Cast Bronze (the
 * default) or Scimitar, is in its block entity (DS30, the id list), switched with the Engineer's Wrench's LOOK. T2.
 */
public class MarinePropellerBlock extends AirPropellerBlock implements EntityBlock {
    public enum Style implements StringRepresentable {
        CAST_BRONZE, SCIMITAR;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public MarinePropellerBlock(boolean large) {
        super(large);
    }

    /** A marine propeller of a later tier, with its own properties (the Ducted, MB-30h). */
    protected MarinePropellerBlock(boolean large, int tier, Properties properties) {
        super(large, tier, properties);
    }

    @Override
    public Drive.Kind kind() {
        return Drive.Kind.MARINE;
    }

    @Override
    public int disc() {
        return heavy() ? 3 : 1;
    }

    @Override
    public double thrust() {
        return 1000 * (heavy() ? MobileConfig.partsMarineLargeThrust() : MobileConfig.partsMarineThrust());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    /** The propeller's look (DS30): a block-entity value, sent to clients for the renderer. */
    public static class Entity extends BlockEntity {
        private Style style = Style.CAST_BRONZE;

        public Entity(BlockPos pos, BlockState state) {
            super(com.mrgregles.bsp_mobile.registry.ModBlocks.MOBILE_MARINE_PROPELLER_ENTITY.get(), pos, state);
        }

        public Style style() {
            return style;
        }

        public void setStyle(Style next) {
            if (next == style) {
                return;
            }
            style = next;
            setChanged();
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putString("Style", style.getSerializedName());
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            style = "scimitar".equals(tag.getString("Style")) ? Style.SCIMITAR : Style.CAST_BRONZE;
        }

        @Override
        public CompoundTag getUpdateTag() {
            return saveWithoutMetadata();
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
