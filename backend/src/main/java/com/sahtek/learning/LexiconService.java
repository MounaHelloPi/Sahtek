package com.sahtek.learning;

import com.sahtek.journal.EventJournal;
import com.sahtek.journal.EventTypes;
import com.sahtek.journal.JournalEvent;
import com.sahtek.recommendation.LearnedEntry;
import com.sahtek.recommendation.LexiconPromotionPolicy;
import com.sahtek.recommendation.LexiconPromotionPolicy.Verdict;
import com.sahtek.recommendation.SamiLearningProperties;
import com.sahtek.recommendation.SamiWordRules;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lexique appris de Sami (ADR 0019). Un client ne peut influencer le lexique que par un vote ; un vote seul ne
 * change rien. Une candidate devient « prête à relire » quand la politique est remplie ; seul un administrateur
 * la promeut. Tout passe par le journal en ajout seul (ADR 0002) : la table des entrées actives se reconstruit
 * depuis lui ({@link #replayActive()}). Les « proposals » du lexique sont la table {@code sami_lexicon_candidates}
 * (ADR 0004 : l'agent propose, le moteur dispose). Horloge injectée (règle 3), seuils en configuration (règle 4).
 */
@Service
public class LexiconService {

    public enum Answer { YES, NO, OTHER, NONE }

    /** Une candidate et ses chiffres, pour l'écran de relecture. */
    public record Candidate(String word, String portionId, String status, int votesFor, int votesAgainst,
                            int distinctClients, double agreement, Instant firstSeen, Instant lastSeen,
                            boolean conflict, List<String> rivals) {}

    public record Entry(String word, String portionId, long version, String reviewer, Instant reviewedAt) {}

    private final JdbcTemplate jdbc;
    private final EventJournal journal;
    private final Clock clock;
    private final java.util.function.Supplier<SamiLearningProperties> propsSource;

    @org.springframework.beans.factory.annotation.Autowired
    public LexiconService(JdbcTemplate jdbc, EventJournal journal, Clock clock, com.sahtek.recommendation.SamiLearningView settings) {
        this(jdbc, journal, clock, (java.util.function.Supplier<SamiLearningProperties>) settings::current);
    }

    public LexiconService(JdbcTemplate jdbc, EventJournal journal, Clock clock, SamiLearningProperties props) {
        this(jdbc, journal, clock, (java.util.function.Supplier<SamiLearningProperties>) () -> props);
    }

    private LexiconService(JdbcTemplate jdbc, EventJournal journal, Clock clock,
                           java.util.function.Supplier<SamiLearningProperties> props) {
        this.jdbc = jdbc;
        this.journal = journal;
        this.clock = clock;
        this.propsSource = props;
    }

    private SamiLearningProperties props() {
        return propsSource.get();
    }

    // ---------------------------------------------------------------- lecture par le parseur

    /** Lexique appris actif : passé au parseur comme argument (version figée par requête). */
    public List<LearnedEntry> activeEntries() {
        return jdbc.query("SELECT word, portion_id FROM sami_lexicon_entries WHERE status = 'ACTIVE' ORDER BY word, portion_id",
                (rs, i) -> new LearnedEntry(rs.getString("word"), rs.getString("portion_id")));
    }

    /** Version du lexique appris : id du dernier événement de promotion encore actif, 0 s'il est vide. */
    public long version() {
        Long v = jdbc.queryForObject("SELECT COALESCE(max(version), 0) FROM sami_lexicon_entries WHERE status = 'ACTIVE'", Long.class);
        return v == null ? 0 : v;
    }

    public List<Entry> activeEntryDetails() {
        return jdbc.query("SELECT word, portion_id, version, reviewer, reviewed_at FROM sami_lexicon_entries "
                        + "WHERE status = 'ACTIVE' ORDER BY word, portion_id",
                (rs, i) -> new Entry(rs.getString("word"), rs.getString("portion_id"), rs.getLong("version"),
                        rs.getString("reviewer"), rs.getTimestamp("reviewed_at").toInstant()));
    }

    // ---------------------------------------------------------------- votes des clients

    /**
     * Enregistre la réponse d'un client à une question. Valide la forme du mot et les portions, applique les
     * plafonds de débit, puis ajoute un vote par couple (un seul par client).
     *
     * @param session        identifiant de session (haché ici, jamais stocké en clair)
     * @param catalogIds     portions du catalogue
     * @param boxTokens      mots des noms de boîtes du client : jamais appris
     * @param offeredIds     portions proposées par la question (réponse NONE)
     * @return nombre de votes pris en compte
     */
    @Transactional
    public int answer(String session, String rawWord, Answer answer, String portionId, String chosenId,
                      List<String> offeredIds, Set<String> catalogIds, Set<String> boxTokens) {
        SamiWordRules.Check check = SamiWordRules.check(rawWord, props(), boxTokens);
        if (!check.ok()) {
            throw new InvalidVoteException(check.reason(), false);
        }
        String word = check.word();
        Map<String, Boolean> votes = new LinkedHashMap<>();
        switch (answer) {
            case YES -> votes.put(known(portionId, catalogIds), true);
            case NO -> votes.put(known(portionId, catalogIds), false);
            case OTHER -> {
                votes.put(known(portionId, catalogIds), false);
                votes.putIfAbsent(known(chosenId, catalogIds), true);
            }
            case NONE -> {
                if (offeredIds == null || offeredIds.isEmpty()) {
                    throw new InvalidVoteException("Aucune portion proposée.", false);
                }
                offeredIds.stream().limit(props().maxCandidatesOffered()).forEach(id -> votes.put(known(id, catalogIds), false));
            }
        }
        Instant now = clock.instant();
        String voter = Hashing.sha256(session);
        rateLimit(voter, now, votes.size());
        journal.lockForWrite();
        journal.append(EventTypes.SAMI_QUESTION_ANSWERED, 1, answerPayload(word, answer, portionId, chosenId));
        int counted = 0;
        for (Map.Entry<String, Boolean> v : votes.entrySet()) {
            counted += vote(voter, word, v.getKey(), v.getValue(), now);
        }
        refresh(word);
        return counted;
    }

    private static Map<String, Object> answerPayload(String word, Answer answer, String portionId, String chosenId) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("word", word);
        p.put("answer", answer.name());
        p.put("portionId", portionId);
        if (chosenId != null) {
            p.put("chosenPortionId", chosenId);
        }
        return p;
    }

    private String known(String id, Set<String> catalogIds) {
        if (id == null || !catalogIds.contains(id)) {
            throw new InvalidVoteException("Portion inconnue.", false);
        }
        return id;
    }

    private void rateLimit(String voter, Instant now, int incoming) {
        Timestamp since = Timestamp.from(now.minus(Duration.ofMinutes(1)));
        Integer mine = jdbc.queryForObject("SELECT count(*) FROM sami_votes WHERE voter = ? AND voted_at > ?",
                Integer.class, voter, since);
        Integer all = jdbc.queryForObject("SELECT count(*) FROM sami_votes WHERE voted_at > ?", Integer.class, since);
        if (mine + incoming > props().maxVotesPerSessionPerMinute() || all + incoming > props().maxVotesPerMinute()) {
            throw new InvalidVoteException("Trop de réponses d'un coup. Réessaie dans une minute.", true);
        }
    }

    /** Un vote pour un couple ; sans effet si le couple est déjà promu ou refusé, ou si ce client a déjà voté. */
    private int vote(String voter, String word, String portionId, boolean positive, Instant now) {
        String status = status(word, portionId);
        if ("REJECTED".equals(status) || "PROMOTED".equals(status)) {
            return 0;
        }
        int inserted = jdbc.update("INSERT INTO sami_votes(voter, word, portion_id, positive, voted_at) "
                + "VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING", voter, word, portionId, positive, Timestamp.from(now));
        if (inserted > 0 && positive) {
            int created = jdbc.update("INSERT INTO sami_lexicon_candidates(word, portion_id, status, first_seen, last_seen) "
                    + "VALUES (?, ?, 'CANDIDATE', ?, ?) ON CONFLICT (word, portion_id) DO UPDATE SET last_seen = EXCLUDED.last_seen",
                    word, portionId, Timestamp.from(now), Timestamp.from(now));
            if (status == null && created > 0) {
                journal.append(EventTypes.LEXICON_CANDIDATE_RECORDED, 1, Map.of("word", word, "portionId", portionId));
            }
        }
        return inserted;
    }

    private String status(String word, String portionId) {
        List<String> r = jdbc.queryForList("SELECT status FROM sami_lexicon_candidates WHERE word = ? AND portion_id = ?",
                String.class, word, portionId);
        return r.isEmpty() ? null : r.get(0);
    }

    // ---------------------------------------------------------------- politique de promotion

    private static final String STATS_SQL = """
            SELECT c.word, c.portion_id, c.status, c.first_seen, c.last_seen,
                   count(v.voter) FILTER (WHERE v.positive) AS votes_for,
                   count(v.voter) FILTER (WHERE NOT v.positive) AS votes_against,
                   count(DISTINCT v.voter) FILTER (WHERE v.positive) AS clients
            FROM sami_lexicon_candidates c
            LEFT JOIN sami_votes v ON v.word = c.word AND v.portion_id = c.portion_id
            %s
            GROUP BY c.word, c.portion_id, c.status, c.first_seen, c.last_seen
            ORDER BY c.word, c.portion_id""";

    /** Efface les candidates périmées, puis passe chaque candidate ouverte à « prête à relire » ou la remet en attente. */
    @Transactional
    public void refresh() {
        purge();
        refreshWhere("WHERE c.status IN ('CANDIDATE', 'READY_FOR_REVIEW')");
    }

    private void refresh(String word) {
        purge();
        for (Candidate c : load("WHERE c.word = ?", word)) {
            apply(c);
        }
    }

    private void refreshWhere(String where) {
        for (Candidate c : load(where)) {
            apply(c);
        }
    }

    private void apply(Candidate c) {
        if (!c.status().equals("CANDIDATE") && !c.status().equals("READY_FOR_REVIEW")) {
            return;
        }
        Verdict verdict = LexiconPromotionPolicy.evaluate(
                new LexiconPromotionPolicy.Votes(c.votesFor(), c.votesAgainst(), c.distinctClients(), c.firstSeen()),
                clock.instant(), props().promotion());
        String next = verdict == Verdict.READY ? "READY_FOR_REVIEW" : "CANDIDATE";
        if (!next.equals(c.status())) {
            jdbc.update("UPDATE sami_lexicon_candidates SET status = ? WHERE word = ? AND portion_id = ?",
                    next, c.word(), c.portionId());
        }
    }

    /** Rétention (ADR 0019) : candidates non promues et votes de plus de {@code candidate-ttl} sont effacés. Les refus restent. */
    private void purge() {
        Timestamp cutoff = Timestamp.from(clock.instant().minus(props().promotion().candidateTtl()));
        jdbc.update("DELETE FROM sami_lexicon_candidates WHERE status IN ('CANDIDATE', 'READY_FOR_REVIEW') AND last_seen < ?", cutoff);
        jdbc.update("DELETE FROM sami_votes WHERE voted_at < ?", cutoff);
    }

    private List<Candidate> load(String where, Object... args) {
        List<Candidate> raw = jdbc.query(STATS_SQL.formatted(where), (rs, i) -> new Candidate(rs.getString("word"),
                rs.getString("portion_id"), rs.getString("status"), rs.getInt("votes_for"), rs.getInt("votes_against"),
                rs.getInt("clients"), 0, rs.getTimestamp("first_seen").toInstant(),
                rs.getTimestamp("last_seen").toInstant(), false, List.of()), args);
        // Conflit : une autre portion pour le même mot détient plus de conflictShare des votes pour ce mot.
        Map<String, Integer> forByWord = new LinkedHashMap<>();
        Map<String, List<String>> portionsByWord = new LinkedHashMap<>();
        for (Candidate c : jdbc.query(STATS_SQL.formatted("WHERE c.word IN (SELECT word FROM sami_lexicon_candidates) "
                        + "AND c.status <> 'REJECTED'"),
                (rs, i) -> new Candidate(rs.getString("word"), rs.getString("portion_id"), rs.getString("status"),
                        rs.getInt("votes_for"), 0, 0, 0, null, null, false, List.of()))) {
            forByWord.merge(c.word(), c.votesFor(), Integer::sum);
            if (c.votesFor() > 0) {
                portionsByWord.computeIfAbsent(c.word(), w -> new ArrayList<>()).add(c.portionId());
            }
        }
        List<Candidate> out = new ArrayList<>();
        for (Candidate c : raw) {
            List<String> rivals = portionsByWord.getOrDefault(c.word(), List.of()).stream()
                    .filter(p -> !p.equals(c.portionId())).toList();
            boolean conflict = LexiconPromotionPolicy.inConflict(c.votesFor(), forByWord.getOrDefault(c.word(), 0),
                    props().promotion().conflictShare());
            int total = c.votesFor() + c.votesAgainst();
            out.add(new Candidate(c.word(), c.portionId(), c.status(), c.votesFor(), c.votesAgainst(),
                    c.distinctClients(), total == 0 ? 0 : (double) c.votesFor() / total, c.firstSeen(), c.lastSeen(),
                    conflict, rivals));
        }
        return out;
    }

    /** Candidates pour l'écran de relecture : « prêtes à relire » d'abord, puis en observation. */
    @Transactional
    public List<Candidate> review() {
        refresh();
        List<Candidate> all = load("WHERE c.status IN ('CANDIDATE', 'READY_FOR_REVIEW')");
        List<Candidate> out = new ArrayList<>(all.stream().filter(c -> c.status().equals("READY_FOR_REVIEW")).toList());
        out.addAll(all.stream().filter(c -> c.status().equals("CANDIDATE")).toList());
        return out;
    }

    // ---------------------------------------------------------------- relecture par l'administrateur

    /** Accepte une candidate prête. En cas de conflit, c'est le choix « une seule portion » : les rivales sont refusées. */
    @Transactional
    public void accept(String reviewer, String word, String portionId) {
        journal.lockForWrite();
        refresh();
        Candidate c = ready(word, portionId);
        if (c.conflict()) {
            for (String rival : c.rivals()) {
                if (List.of("CANDIDATE", "READY_FOR_REVIEW").contains(String.valueOf(status(word, rival)))) {
                    markRejected(reviewer, word, rival);
                }
            }
        }
        promote(reviewer, word, portionId, "REVIEW");
    }

    /** « Mot ambigu » : le mot désigne plusieurs portions ; Sami demandera « lequel ». Promeut le couple et ses rivales ouvertes. */
    @Transactional
    public void acceptAmbiguous(String reviewer, String word, String portionId) {
        journal.lockForWrite();
        refresh();
        Candidate c = ready(word, portionId);
        promote(reviewer, word, portionId, "AMBIGUOUS");
        for (String rival : c.rivals()) {
            if (List.of("CANDIDATE", "READY_FOR_REVIEW").contains(String.valueOf(status(word, rival)))) {
                promote(reviewer, word, rival, "AMBIGUOUS");
            }
        }
    }

    /** Refuse une candidate : elle n'est jamais re-proposée. */
    @Transactional
    public void reject(String reviewer, String word, String portionId) {
        journal.lockForWrite();
        String st = status(word, portionId);
        if (!List.of("CANDIDATE", "READY_FOR_REVIEW").contains(String.valueOf(st))) {
            throw new LexiconStateException("Candidate introuvable ou déjà traitée.");
        }
        markRejected(reviewer, word, portionId);
    }

    /** Retire une entrée active du lexique appris ; l'historique reste dans le journal. */
    @Transactional
    public void revoke(String reviewer, String word, String portionId) {
        journal.lockForWrite();
        int n = jdbc.update("UPDATE sami_lexicon_entries SET status = 'REVOKED' WHERE word = ? AND portion_id = ? AND status = 'ACTIVE'",
                word, portionId);
        if (n == 0) {
            throw new LexiconStateException("Entrée introuvable ou déjà révoquée.");
        }
        jdbc.update("UPDATE sami_lexicon_candidates SET status = 'REJECTED' WHERE word = ? AND portion_id = ?", word, portionId);
        journal.append(EventTypes.LEXICON_ENTRY_REVOKED, 1, Map.of("word", word, "portionId", portionId, "reviewer", reviewer));
    }

    /**
     * Corrige un mot appris : retire l'ancien sens et en pose un nouveau choisi par l'administrateur (deux événements du
     * journal). Le mot reste en lettres latines et la portion doit exister ; pas de seuil de votes, c'est une décision admin.
     */
    @Transactional
    public void correct(String reviewer, String word, String oldPortionId, String newPortionId, Set<String> catalogIds) {
        if (!catalogIds.contains(newPortionId)) {
            throw new LexiconStateException("Portion inconnue.");
        }
        if (oldPortionId.equals(newPortionId)) {
            throw new LexiconStateException("Choisis une autre portion.");
        }
        revoke(reviewer, word, oldPortionId);
        promote(reviewer, word, newPortionId, "ADMIN_CORRECTION");
    }

    private Candidate ready(String word, String portionId) {
        return load("WHERE c.word = ? AND c.portion_id = ? AND c.status = 'READY_FOR_REVIEW'", word, portionId).stream()
                .findFirst().orElseThrow(() -> new LexiconStateException(
                        "Cette candidate n'est pas prête à relire : les seuils ne sont pas atteints."));
    }

    private void promote(String reviewer, String word, String portionId, String how) {
        long version = journal.append(EventTypes.LEXICON_ENTRY_PROMOTED, 1,
                Map.of("word", word, "portionId", portionId, "reviewer", reviewer, "how", how));
        jdbc.update("INSERT INTO sami_lexicon_entries(word, portion_id, status, version, reviewer, reviewed_at) "
                        + "VALUES (?, ?, 'ACTIVE', ?, ?, ?) ON CONFLICT (word, portion_id) DO UPDATE SET status = 'ACTIVE', "
                        + "version = EXCLUDED.version, reviewer = EXCLUDED.reviewer, reviewed_at = EXCLUDED.reviewed_at",
                word, portionId, version, reviewer, Timestamp.from(clock.instant()));
        jdbc.update("UPDATE sami_lexicon_candidates SET status = 'PROMOTED' WHERE word = ? AND portion_id = ?", word, portionId);
    }

    private void markRejected(String reviewer, String word, String portionId) {
        jdbc.update("UPDATE sami_lexicon_candidates SET status = 'REJECTED' WHERE word = ? AND portion_id = ?", word, portionId);
        journal.append(EventTypes.LEXICON_ENTRY_REJECTED, 1, Map.of("word", word, "portionId", portionId, "reviewer", reviewer));
    }

    // ---------------------------------------------------------------- reconstruction depuis le journal

    /** Entrées actives telles que le journal les raconte : doit être égal à {@link #activeEntries()} (ADR 0002). */
    public Set<LearnedEntry> replayActive() {
        Set<LearnedEntry> active = new LinkedHashSet<>();
        for (JournalEvent e : journal.readByTypes(List.of(EventTypes.LEXICON_ENTRY_PROMOTED, EventTypes.LEXICON_ENTRY_REVOKED))) {
            LearnedEntry entry = new LearnedEntry(e.payload().get("word").asText(), e.payload().get("portionId").asText());
            if (e.type().equals(EventTypes.LEXICON_ENTRY_PROMOTED)) {
                active.add(entry);
            } else {
                active.remove(entry);
            }
        }
        return active;
    }
}
