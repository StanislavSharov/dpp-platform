package com.stanislavsharov.dpp.passportdraft;

import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import com.stanislavsharov.dpp.passportdraft.domain.PassportDraft;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class PassportDraftTest {
    private PassportDraft draft(String title, Map<String, Object> data) {
        return new PassportDraft(mock(Passport.class), mock(PassportSchemaVersion.class), title, data);
    }

    @Test
    @SuppressWarnings("unchecked")
    void nestedInputAndOutputCannotMutateStoredData() {
        Map<String, Object> child = new HashMap<>();
        child.put("value", 100);
        List<Object> list = new ArrayList<>(Arrays.asList(child, null, true, 1.5f));
        Map<String, Object> data = new HashMap<>();
        data.put("items", list);
        PassportDraft draft = draft("  Title  ", data);
        child.put("value", -1);
        list.clear();
        data.clear();
        List<Object> stored = (List<Object>) draft.getData().get("items");
        assertEquals(100, ((Map<?, ?>) stored.getFirst()).get("value"));
        assertNull(stored.get(1));
        assertEquals("Title", draft.getTitle());
        assertThrows(UnsupportedOperationException.class, () -> stored.add("bad"));
        assertThrows(UnsupportedOperationException.class, () -> ((Map<String, Object>) stored.getFirst()).put("value", 0));
        assertThrows(UnsupportedOperationException.class, () -> draft.getData().clear());
        draft.replaceData(Map.of());
        assertTrue(draft.getData().isEmpty());
    }

    @Test
    void rejectsInvalidTitlesAndNonJsonValues() {
        for (String title : Arrays.asList(null, "", " \t\n", "a".repeat(121))) {
            assertThrows(IllegalArgumentException.class, () -> draft(title, Map.of()));
        }
        assertThrows(IllegalArgumentException.class, () -> draft("Title", null));
        assertThrows(IllegalArgumentException.class, () -> draft("Title", Map.of("bad", new Object())));
        assertThrows(IllegalArgumentException.class, () -> draft("Title", Map.of("bad", Double.NaN)));
        Map<String, Object> cyclic = new HashMap<>();
        cyclic.put("self", cyclic);
        assertThrows(IllegalArgumentException.class, () -> draft("Title", cyclic));
    }
}
