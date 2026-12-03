package com.example.library_system.auditing;

import com.example.library_system.entity.LibraryRevision;
import org.hibernate.envers.RevisionListener;

public class LibraryRevisionListener implements RevisionListener {

    private final SecurityAuditorAware auditorAware = new SecurityAuditorAware();

    @Override
    public void newRevision(Object revisionEntity) {
        LibraryRevision revision = (LibraryRevision) revisionEntity;
        revision.setUsername(auditorAware.getCurrentAuditor().orElse(SecurityAuditorAware.SYSTEM));
    }
}
