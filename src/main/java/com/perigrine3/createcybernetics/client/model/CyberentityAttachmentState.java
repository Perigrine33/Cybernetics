package com.perigrine3.createcybernetics.client.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public final class CyberentityAttachmentState {
    private final List<CyberentityAttachment> attachments = new ArrayList<>();
    private final Set<CyberentityAttachment> enchanted = Collections.newSetFromMap(new IdentityHashMap<>());

    public void clear() {
        attachments.clear();
        enchanted.clear();
    }

    public void add(CyberentityAttachment attachment) {
        attachments.add(attachment);
    }

    public void add(CyberentityAttachment attachment, boolean glint) {
        add(attachment);
        if (glint) enchanted.add(attachment);
    }

    public boolean hasGlint(CyberentityAttachment attachment) {
        return enchanted.contains(attachment);
    }

    public boolean isEmpty() {
        return attachments.isEmpty();
    }

    public List<CyberentityAttachment> all() {
        return Collections.unmodifiableList(attachments);
    }
}
