package com.my365days.modules;

import com.my365days.connect.Vault;
import java.util.*;
import org.springframework.stereotype.Component;

/**
 * Keeps journal entries encrypted in the database when the server has a TOKEN_KEY. Entries written without one stay readable.
 * Losing or changing the key makes encrypted entries unreadable.
 */
@Component
public class JournalSeal {
    private static final String MARK = "enc:v1:";
    private final Vault vault;

    JournalSeal(Vault vault) {
        this.vault = vault;
    }

    private static final String FIELD = "text";

    /** For journal records only. */
    Map<String, Object> close(Map<String, Object> data) {
        if (!vault.ready() || !(data.get(FIELD) instanceof String s)) return data;
        Map<String, Object> out = new LinkedHashMap<>(data);
        out.put(FIELD, MARK + vault.seal(s));
        return out;
    }

    /** Safe on any record: text that merely looks sealed is left as it is. */
    public void open(Map<String, Object> data) {
        if (!vault.ready() || !(data.get(FIELD) instanceof String s) || !s.startsWith(MARK)) return;
        try {
            data.put(FIELD, vault.open(s.substring(MARK.length())));
        } catch (RuntimeException notOurs) {
            // Kept as stored.
        }
    }
}
