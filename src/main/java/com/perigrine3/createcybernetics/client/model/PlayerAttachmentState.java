package com.perigrine3.createcybernetics.client.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public final class PlayerAttachmentState {
    private final List<PlayerAttachment> attachments = new ArrayList<>();
    private final Set<PlayerAttachment> enchanted = Collections.newSetFromMap(new IdentityHashMap<>());

    public void clear() {
        attachments.clear();
        enchanted.clear();
    }

    public void add(PlayerAttachment a) {
        attachments.add(a);
    }

    public void add(PlayerAttachment attachment, boolean glint) {
        add(attachment);
        if (glint) enchanted.add(attachment);
    }

    public boolean hasGlint(PlayerAttachment attachment) {
        return enchanted.contains(attachment);
    }

    public boolean isEmpty() {
        return attachments.isEmpty();
    }

    public List<PlayerAttachment> all() {
        return Collections.unmodifiableList(attachments);
    }
}
