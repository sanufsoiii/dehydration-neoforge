package net.dehydration.fluid.storage;

/**
 * Port helper: Fabric's {@code Storage#supportsInsertion()} has no NeoForge counterpart. The fluid handlers of this mod
 * implement it with the value their Fabric storages had (see {@link FluidLevels#supportsInsertion}).
 */
public interface InsertionSupport {

    boolean supportsInsertion();
}
