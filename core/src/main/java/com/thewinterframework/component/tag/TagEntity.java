package com.thewinterframework.component.tag;

import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;

/** Represents an entity that can be tagged. */
public interface TagEntity {

    /**
     * Gets the tag resolver for this entity.
     *
     * @param id the id of the entity
     * @return the tag resolver
     */
    @NotNull
    TagResolver resolver(@NotNull String id);

    /**
     * Gets the tag resolver for this entity.
     *
     * @param id the id of the entity
     * @param value the value of the entity
     * @return the tag resolver key
     */
    static @NotNull String placeholder(@NotNull String id, @NotNull String value) {
        return id + "_" + value;
    }
}
