package com.iran.auth;

import com.iran.family.KinshipWordsService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Per-user preferences. For now: the language of relationship words. */
@RestController
@RequestMapping("/api/v1/me/preferences")
public class PreferencesController {

    private final KinshipWordsService words;

    public PreferencesController(KinshipWordsService words) {
        this.words = words;
    }

    public record Preferences(String kinshipLanguage, List<KinshipWordsService.LanguageOption> kinshipLanguages) {}

    public record PreferencesRequest(String kinshipLanguage) {}

    @GetMapping
    public Preferences get() {
        return new Preferences(words.preferredCode(), KinshipWordsService.languages());
    }

    @PutMapping
    public Preferences put(@RequestBody PreferencesRequest req) {
        return new Preferences(words.setPreferred(req.kinshipLanguage()), KinshipWordsService.languages());
    }
}
