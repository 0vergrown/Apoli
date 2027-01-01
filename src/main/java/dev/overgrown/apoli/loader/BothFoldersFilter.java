package dev.overgrown.apoli.loader;

import net.minecraft.server.packs.resources.ResourceFilterSection;

import java.util.List;

public final class BothFoldersFilter extends ResourceFilterSection {
    private final ResourceFilterSection filter;

    public BothFoldersFilter(ResourceFilterSection filter) {
        super(List.of());
        this.filter = filter;
    }

    @Override
    public boolean isNamespaceFiltered(String namespace) {
        return this.filter.isNamespaceFiltered(namespace);
    }

    @Override
    public boolean isPathFiltered(String path) {
        if (this.filter.isPathFiltered(path)) return true;
        String other = PackFolders.other(path);
        return other != null && this.filter.isPathFiltered(other);
    }
}
