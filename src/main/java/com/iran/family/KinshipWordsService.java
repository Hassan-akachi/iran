package com.iran.family;

import com.iran.auth.CurrentUser;
import com.iran.auth.User;
import com.iran.auth.UserRepository;
import com.iran.common.DomainRuleException;
import com.iran.common.NotFoundException;
import com.iran.kinship.FamilyGraph;
import com.iran.kinship.KinshipCalculator;
import com.iran.kinship.KinshipResult;
import com.iran.kinship.KinshipShape;
import com.iran.kinship.KinshipTerms;
import com.iran.kinship.KinshipTerms.Lang;
import com.iran.member.FamilyAccess;
import com.iran.member.FamilyMember;
import com.iran.member.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * "How are we related?" in the viewer's language, with the family's own words where they've
 * set any, and the editor for those words.
 */
@Service
public class KinshipWordsService {

    private final FamilyGraphService graphs;
    private final FamilyKinshipTermRepository terms;
    private final UserRepository users;
    private final FamilyAccess access;
    private final KinshipCalculator calculator = new KinshipCalculator();

    public KinshipWordsService(FamilyGraphService graphs, FamilyKinshipTermRepository terms, UserRepository users,
                               FamilyAccess access) {
        this.graphs = graphs;
        this.terms = terms;
        this.users = users;
        this.access = access;
    }

    /** label = the word in the chosen language; english = the English label, for a hint underneath. */
    public record KinshipResponse(String label, String english, String termKey, String language, boolean related,
                                  List<UUID> pathIds, List<String> pathNames) {}

    public record TermRow(String key, String meaning, String defaultTerm, String term, boolean custom) {}

    public record TermsResponse(String language, String languageName, boolean canEdit, List<TermRow> terms) {}

    public record LanguageOption(String code, String name) {}

    public static List<LanguageOption> languages() {
        return Arrays.stream(Lang.values()).map(l -> new LanguageOption(l.name(), l.label)).toList();
    }

    @Transactional(readOnly = true)
    public KinshipResponse describe(UUID familyId, UUID from, UUID to, String langParam) {
        access.require(familyId, Role.VIEWER);
        FamilyGraph g = graphs.loadGraph(familyId); // one load for both the English label and the shape
        if (!g.contains(from)) throw new NotFoundException("Person " + from + " not found in this family");
        if (!g.contains(to)) throw new NotFoundException("Person " + to + " not found in this family");
        KinshipResult english = calculator.describe(g, from, to);
        Lang lang = langParam != null ? Lang.parse(langParam) : preferred();
        KinshipShape shape = KinshipShape.analyse(g, from, to);
        KinshipTerms.Term t = KinshipTerms.render(shape, lang, english.label(), overrides(familyId, lang));
        return new KinshipResponse(t.text(), english.label(), t.key(), lang.name(), english.related(),
                english.pathIds(), english.pathNames());
    }

    @Transactional(readOnly = true)
    public TermsResponse terms(UUID familyId, String langParam) {
        FamilyMember me = access.require(familyId, Role.VIEWER);
        Lang lang = Lang.parse(langParam);
        Map<String, String> custom = overrides(familyId, lang);
        List<TermRow> rows = KinshipTerms.catalogue(lang).stream()
                .map(e -> new TermRow(e.key(), e.meaning(), e.term(), custom.getOrDefault(e.key(), e.term()),
                        custom.containsKey(e.key())))
                .toList();
        return new TermsResponse(lang.name(), lang.label, me.getRole().atLeast(Role.ADMIN), rows);
    }

    /**
     * Set or reset the family's words. A null or blank value (or the default itself) resets the
     * word to the default. Admins only: the words appear for everyone in the family.
     */
    @Transactional
    public TermsResponse update(UUID familyId, String langParam, Map<String, String> changes) {
        FamilyMember me = access.require(familyId, Role.ADMIN);
        Lang lang = Lang.parse(langParam);
        if (lang == Lang.EN) throw new DomainRuleException("English words can't be changed");
        Map<String, String> defaults = KinshipTerms.catalogue(lang).stream()
                .collect(Collectors.toMap(KinshipTerms.Entry::key, KinshipTerms.Entry::term));
        Map<String, FamilyKinshipTerm> existing = terms.findByFamilyIdAndLang(familyId, lang.name()).stream()
                .collect(Collectors.toMap(FamilyKinshipTerm::getTermKey, t -> t));

        for (Map.Entry<String, String> c : changes.entrySet()) {
            if (!defaults.containsKey(c.getKey())) throw new DomainRuleException("Unknown word: " + c.getKey());
            String value = c.getValue() == null ? "" : c.getValue().strip();
            if (value.length() > 60) throw new DomainRuleException("Words are 60 characters at most");
            FamilyKinshipTerm row = existing.get(c.getKey());
            if (value.isEmpty() || value.equals(defaults.get(c.getKey()))) {
                if (row != null) terms.delete(row);
                continue;
            }
            if (row == null) {
                row = new FamilyKinshipTerm();
                row.setFamilyId(familyId);
                row.setLang(lang.name());
                row.setTermKey(c.getKey());
            }
            row.setTerm(value);
            row.setUpdatedBy(me.getUserId());
            row.setUpdatedAt(OffsetDateTime.now());
            terms.save(row);
        }
        terms.flush();
        return terms(familyId, lang.name());
    }

    @Transactional(readOnly = true)
    public String preferredCode() {
        return preferred().name();
    }

    @Transactional
    public String setPreferred(String code) {
        Lang lang = Lang.parse(code);
        if (!lang.name().equalsIgnoreCase(code == null ? "" : code.trim())) {
            throw new DomainRuleException("Unknown language: " + code);
        }
        User u = users.findById(CurrentUser.id()).orElseThrow();
        u.setKinshipLanguage(lang.name());
        return lang.name();
    }

    private Lang preferred() {
        return users.findById(CurrentUser.id()).map(u -> Lang.parse(u.getKinshipLanguage())).orElse(Lang.EN);
    }

    private Map<String, String> overrides(UUID familyId, Lang lang) {
        if (lang == Lang.EN) return Map.of();
        return terms.findByFamilyIdAndLang(familyId, lang.name()).stream()
                .collect(Collectors.toMap(FamilyKinshipTerm::getTermKey, FamilyKinshipTerm::getTerm));
    }
}
