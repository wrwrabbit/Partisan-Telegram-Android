package org.telegram.messenger.partisan.deferredactions;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class DeferredAction {
    public enum StartupPhase {
        BEFORE_ACCOUNTS_INIT,
        AFTER_ACCOUNTS_INIT
    }

    public String id = UUID.randomUUID().toString();

    public abstract String getKey();

    public abstract StartupPhase getStartupPhase();

    public abstract void execute(Runnable onComplete);
}
