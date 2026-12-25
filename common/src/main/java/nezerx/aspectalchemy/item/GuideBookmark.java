package nezerx.aspectalchemy.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * NBT-backed bookmark stored on {@code aspectalchemy:alchemists_guide} stacks (1.20.1).
 * Tracks the last opened Modonomicon entry ID and page index.
 */
public record GuideBookmark(ResourceLocation entryId, int pageIndex) {
    public static final String TAG_BOOKMARK = "AspectGuideBookmark";
    private static final String TAG_ENTRY = "Entry";
    private static final String TAG_PAGE = "Page";

    public void encode(FriendlyByteBuf buf) {
        buf.writeResourceLocation(this.entryId);
        buf.writeVarInt(Math.max(0, this.pageIndex));
    }

    public static GuideBookmark decode(FriendlyByteBuf buf) {
        ResourceLocation entry = buf.readResourceLocation();
        int page = Math.max(0, buf.readVarInt());
        return new GuideBookmark(entry, page);
    }

    public static @Nullable GuideBookmark get(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTag()) {
            return null;
        }
        CompoundTag root = stack.getTag();
        if (root == null || !root.contains(TAG_BOOKMARK, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag bm = root.getCompound(TAG_BOOKMARK);
        String rawEntry = bm.getString(TAG_ENTRY);
        ResourceLocation entryId = ResourceLocation.tryParse(rawEntry);
        if (entryId == null) {
            return null;
        }
        return new GuideBookmark(entryId, Math.max(0, bm.getInt(TAG_PAGE)));
    }

    public static void set(ItemStack stack, @Nullable GuideBookmark bookmark) {
        if (stack.isEmpty()) {
            return;
        }
        if (bookmark == null || bookmark.entryId() == null) {
            if (stack.hasTag()) {
                stack.getTag().remove(TAG_BOOKMARK);
            }
            return;
        }
        CompoundTag bm = new CompoundTag();
        bm.putString(TAG_ENTRY, bookmark.entryId().toString());
        bm.putInt(TAG_PAGE, Math.max(0, bookmark.pageIndex()));
        stack.getOrCreateTag().put(TAG_BOOKMARK, bm);
    }
}
