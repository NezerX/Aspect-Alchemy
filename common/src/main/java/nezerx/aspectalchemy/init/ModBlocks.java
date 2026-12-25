package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.block.AspectCauldronBlock;
import nezerx.aspectalchemy.block.AspectEmptyCauldronBlock;
import nezerx.aspectalchemy.block.PlacedBottlesBlock;
import nezerx.aspectalchemy.block.SpilledPotionBlock;
import net.minecraft.world.level.block.SoundType;

import java.util.function.Supplier;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.BLOCK);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.ITEM);

    public static final RegistrySupplier<Block> ASPECT_EMPTY_CAULDRON = registerBlock("aspect_empty_cauldron",
            () -> new AspectEmptyCauldronBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON)
                    .noOcclusion()
                    .randomTicks()
                    .strength(2.0f, 3.0f)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistrySupplier<Block> ASPECT_CAULDRON = registerBlock("aspect_cauldron",
            () -> new AspectCauldronBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON)
                    .noOcclusion()
                    .strength(2.0f, 3.0f)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistrySupplier<Block> SPILLED_POTION = BLOCKS.register("spilled_potion",
            () -> new SpilledPotionBlock(BlockBehaviour.Properties.of()
                    .noCollission()
                    .replaceable()
                    .noOcclusion()
                    .strength(0.0F)
                    .noLootTable()
                    .pushReaction(PushReaction.DESTROY))
    );

    public static final RegistrySupplier<Block> PLACED_BOTTLES = BLOCKS.register("placed_bottles",
            () -> new PlacedBottlesBlock(BlockBehaviour.Properties.of()
                    .noOcclusion()
                    .lightLevel(PlacedBottlesBlock::lightLevelFor)
                    .strength(0.2F)
                    .sound(SoundType.GLASS)
                    .noLootTable()
                    .pushReaction(PushReaction.DESTROY))
    );

    private static RegistrySupplier<Block> registerBlock(String name, Supplier<Block> blockSupplier) {
        RegistrySupplier<Block> block = BLOCKS.register(name, blockSupplier);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public static void register() {
        BLOCKS.register();
        ITEMS.register();
    }
}