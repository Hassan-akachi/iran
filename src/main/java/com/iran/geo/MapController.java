package com.iran.geo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** The family migration map: where everyone's roots are, where they were born, where they live now. */
@RestController
public class MapController {

    private final MapService maps;

    public MapController(MapService maps) {
        this.maps = maps;
    }

    @GetMapping("/api/v1/families/{familyId}/map")
    public MigrationMap.Result map(@PathVariable UUID familyId) {
        return maps.map(familyId);
    }
}
