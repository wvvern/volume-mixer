// Synced from settings-ui (Apache-2.0).
package dev.volumemixer.settingsui.api;

import dev.volumemixer.settingsui.internal.page.PlaceData;

public interface Place {
    static Place of(Text name, Icon icon, String... path) { return new PlaceData(name, icon, path); }

    Place gap();

    Place first();
}
