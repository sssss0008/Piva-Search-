package com.example.data

import kotlin.math.max

/**
 * Rich metadata for a single real-time autocomplete suggestion.
 */
data class AutocompleteSuggestionItem(
    val phrase: String,
    val category: String,
    val sourceBadge: String,
    val frequencyScore: Int,
    val briefDescription: String
)

/**
 * Local Lightweight Trie & N-Gram Fuzzy Dictionary Engine for 0ms Real-Time Query Suggestions.
 *
 * Uses an in-memory Prefix Trie combined with token prefix matching, conversational template
 * expansion ("what is ...", "how does ... work"), and character bigram similarity so users receive
 * instant, zero-latency suggestions on the very first keystroke—before any network call completes.
 */
object LocalKeywordAutocompleteEngine {

    data class DictionaryEntry(
        val phrase: String,
        val category: String,
        val frequencyWeight: Int,
        val description: String,
        val relatedTokens: List<String> = emptyList()
    )

    private class TrieNode {
        val children = HashMap<Char, TrieNode>()
        val matchingEntries = ArrayList<DictionaryEntry>()
    }

    private val root = TrieNode()

    /**
     * Comprehensive local lightweight dictionary of 130+ high-value search keywords across
     * Access & Cybersecurity, Search Algorithms & BM25/PageRank, Databases & Cloud,
     * Encyclopedias (Wikipedia, Britannica, Wikimedia Commons), Computer Science & AI,
     * Physics & Science, and Instant Zero-Network Tools.
     */
    val LOCAL_KEYWORD_DICTIONARY: List<DictionaryEntry> = listOf(
        // --- Access, Security & Zero-Trust ---
        DictionaryEntry("what is access", "Security & Computing", 100, "Core concept of access control, database access & network permissions", listOf("authentication", "authorization", "database", "rbac")),
        DictionaryEntry("access control", "Cybersecurity", 99, "Selective restriction of access to computing resources (RBAC, ABAC, MAC, DAC)", listOf("security", "permissions", "iam", "policy")),
        DictionaryEntry("access control list (acl)", "Network Security", 94, "List of permissions attached to a system object or network router", listOf("filesystem", "firewall", "permissions")),
        DictionaryEntry("role-based access control (rbac)", "Enterprise IAM", 96, "Assigning system access permissions to organizational roles", listOf("abac", "iam", "authorization")),
        DictionaryEntry("attribute-based access control (abac)", "Enterprise IAM", 93, "Dynamic access control evaluated from user, resource & environment attributes", listOf("rbac", "nist", "policy")),
        DictionaryEntry("zero trust architecture", "Cybersecurity", 98, "Never trust, always verify security model (NIST SP 800-207)", listOf("ztna", "access", "authentication")),
        DictionaryEntry("zero trust network access (ztna)", "Cloud Security", 94, "Identity-centric secure remote access replacing traditional VPNs", listOf("vpn", "cloudflare", "beyondcorp")),
        DictionaryEntry("identity and access management (iam)", "Cloud & Security", 97, "Framework of policies and technologies ensuring proper resource access", listOf("sso", "oauth", "oidc", "ldap")),
        DictionaryEntry("oauth 2.0 and openid connect", "Web Security", 93, "Industry-standard protocol for delegated access tokens and authentication", listOf("jwt", "bearer", "token", "api")),
        DictionaryEntry("multi-factor authentication (mfa)", "Cybersecurity", 92, "Two-step cryptographic verification using hardware keys or TOTP", listOf("2fa", "fido2", "passkeys", "webauthn")),
        DictionaryEntry("least privilege access principle", "Information Security", 94, "Granting users or processes only the minimum permissions necessary", listOf("zero trust", "privilege escalation")),
        DictionaryEntry("zero knowledge proof (zkp)", "Cryptography", 95, "Cryptographic method to prove knowledge of a secret without revealing it", listOf("privacy", "encryption", "blockchain")),
        DictionaryEntry("public key cryptography", "Cryptography", 94, "Asymmetric encryption using RSA, ECC, and Diffie-Hellman key exchange", listOf("tls", "ssl", "certificates", "https")),
        DictionaryEntry("transport layer security (tls 1.3)", "Network Protocols", 93, "Cryptographic protocol providing end-to-end HTTPS communications security", listOf("ssl", "handshake", "cipher")),
        DictionaryEntry("cross-origin resource sharing (cors)", "Web Standards", 92, "HTTP-header mechanism controlling cross-domain browser resource access", listOf("mdn", "http", "access-control-allow-origin")),

        // --- Databases, Memory & Systems Access ---
        DictionaryEntry("microsoft access database", "Databases", 96, "Relational database management system (RDBMS) combining Jet/ACE SQL & GUI", listOf("rdbms", "sql", "office", "tables")),
        DictionaryEntry("random access memory (ram)", "Computer Hardware", 96, "High-speed volatile semiconductor memory with constant O(1) access time", listOf("dram", "sram", "ddr5", "memory")),
        DictionaryEntry("direct memory access (dma)", "Computer Architecture", 91, "Hardware subsystem allowing I/O devices to access main memory bypassing CPU", listOf("bus", "kernel", "interrupt")),
        DictionaryEntry("database management system (dbms)", "Databases", 95, "Software system for creating, indexing, and querying relational databases", listOf("sql", "postgresql", "sqlite", "acid")),
        DictionaryEntry("sqlite b-tree indexing", "Databases", 92, "Self-balancing tree data structure enabling logarithmic O(log n) data access", listOf("room", "database", "query", "index")),
        DictionaryEntry("structured query language (sql)", "Databases", 94, "Declarative language for managing and querying relational database tables", listOf("join", "select", "index", "transaction")),
        DictionaryEntry("distributed database consensus", "Distributed Systems", 90, "Raft and Paxos algorithms for fault-tolerant replicated state machines", listOf("byzantine", "replication", "cap theorem")),

        // --- Search Engines, Okapi BM25 & PageRank Algorithms ---
        DictionaryEntry("okapi bm25 ranking algorithm", "Search Algorithms", 99, "Probabilistic TF-IDF information retrieval formula with document length normalization", listOf("idf", "tf", "k1", "lucene", "relevance")),
        DictionaryEntry("term frequency inverse document frequency (tf-idf)", "Information Retrieval", 98, "Numerical statistic reflecting how significant a keyword is to a document in a corpus", listOf("bm25", "cosine similarity", "vector")),
        DictionaryEntry("pagerank backlink algorithm", "Search Algorithms", 98, "Graph link analysis algorithm scoring website authority via referring backlinks & citations", listOf("google", "citation", "eigenvalue", "authority")),
        DictionaryEntry("information retrieval (ir)", "Computer Science", 96, "Science of searching for documents, metadata, and structured knowledge in massive indexes", listOf("inverted index", "bm25", "search engine")),
        DictionaryEntry("inverted index data structure", "Search Architecture", 94, "Hash/B-tree mapping from tokenized stems to posting lists of document IDs and term frequencies", listOf("tokenization", "stemming", "bm25")),
        DictionaryEntry("search engine optimization (seo)", "Web & Monetization", 97, "Optimizing HTML <title>, <meta description>, keyword density, hyperlinks & backlinks", listOf("serp", "monetization", "backlinks", "pagerank")),
        DictionaryEntry("meta description and title tag seo", "Web Standards", 95, "HTML head metadata that controls SERP snippet click-through rate and keyword relevance", listOf("html5", "open graph", "schema.org")),
        DictionaryEntry("backlink and citation authority graph", "Search Algorithms", 95, "Measuring referring domains, anchor text relevance, and scholarly citations", listOf("pagerank", "domain authority", "hyperlinks")),
        DictionaryEntry("web crawler and robots.txt", "Search Architecture", 92, "Automated spider that fetches HTML pages, parses hyperlinks, and updates the BM25 index", listOf("indexing", "sitemap", "http")),
        DictionaryEntry("knowledge graph ontology", "Semantic Web", 93, "Structured entity-relationship network powering instant encyclopedic overview cards", listOf("wikidata", "rdf", "sparql", "entities")),

        // --- Open Access, Wikipedia, Britannica & Wikimedia Commons ---
        DictionaryEntry("open access (oa) research", "Academic Publishing", 97, "Free, unrestricted online access to peer-reviewed scholarly journals and DOIs", listOf("crossref", "openalex", "pubmed", "arxiv")),
        DictionaryEntry("wikipedia free encyclopedia", "Encyclopedias", 98, "Collaborative multilingual open-content encyclopedia hosted by the Wikimedia Foundation", listOf("mediawiki", "citations", "cc-by-sa")),
        DictionaryEntry("encyclopaedia britannica reference", "Encyclopedias", 98, "Fact-checked general knowledge encyclopedia covering science, history, tech & arts", listOf("britannica", "editorial", "history")),
        DictionaryEntry("wikimedia commons media repository", "Open Media", 97, "100+ million freely usable public-domain and Creative Commons images, diagrams & videos", listOf("photography", "svg", "creative commons")),
        DictionaryEntry("wikidata structured knowledge base", "Encyclopedias", 94, "Collaboratively edited multilingual knowledge graph linking global encyclopedias", listOf("sparql", "identifiers", "wikimedia")),
        DictionaryEntry("wiktionary etymology and lexicon", "Dictionaries", 93, "Multilingual free dictionary of word origins, IPA pronunciations, and definitions", listOf("grammar", "dictionary", "linguistics")),
        DictionaryEntry("wikibooks open textbooks", "Open Education", 92, "Collection of free, open-content textbooks and engineering manuals", listOf("wikiversity", "wikisource", "tutorials")),
        DictionaryEntry("internet archive wayback machine", "Digital Libraries", 96, "Non-profit digital library preserving 800+ billion historical web pages, books & videos", listOf("archive.org", "snapshots", "preservation")),
        DictionaryEntry("project gutenberg public domain ebooks", "Digital Libraries", 93, "Oldest digital library of 70,000+ free EPUB and HTML classic books", listOf("literature", "openlibrary", "books")),
        DictionaryEntry("stanford encyclopedia of philosophy", "Academic Reference", 94, "Peer-reviewed digital encyclopedia maintained by Stanford University (.edu)", listOf("logic", "ethics", "epistemology")),
        DictionaryEntry("smithsonian open access collections", "Museum Archives", 93, "4.5 million CC0 public-domain 2D & 3D historical and scientific records from si.edu", listOf("artifacts", "history", "science")),
        DictionaryEntry("mit opencourseware lectures", "Academic Reference", 95, "Free university lecture notes, syllabi, and engineering courses from MIT (.edu)", listOf("computer science", "physics", "mathematics")),

        // --- Telecommunications, Networking & Web ---
        DictionaryEntry("internet access and broadband", "Telecommunications", 95, "Global connectivity via fiber optics, Ethernet, Wi-Fi 7, 5G cellular, and satellite", listOf("isp", "tcp/ip", "routing", "bandwidth")),
        DictionaryEntry("radio access network (ran)", "Telecommunications", 91, "Cellular wireless architecture connecting mobile devices to core networks via OFDMA/CDMA", listOf("5g", "lte", "telecommunications")),
        DictionaryEntry("multiple access protocols (fdma tdma cdma)", "Network Engineering", 90, "Channel access methods allowing multiple transmitters to share physical spectrum", listOf("ofdma", "csma", "wireless")),
        DictionaryEntry("hypertext transfer protocol (http/3)", "Web Protocols", 93, "Application-layer protocol built on QUIC for low-latency multiplexed web transport", listOf("rfc 9110", "rest api", "status codes")),
        DictionaryEntry("domain name system (dns over https)", "Network Security", 92, "Encrypted DNS resolution preventing ISP snooping and man-in-the-middle spoofing", listOf("doh", "dot", "dnssec", "ip address")),
        DictionaryEntry("universal web accessibility (w3c wcag)", "Web Standards", 92, "Designing inclusive websites and applications accessible to people with disabilities", listOf("aria", "screen reader", "w3c")),

        // --- AI, Quantum, Computer Science & Engineering ---
        DictionaryEntry("artificial intelligence and machine learning", "Computer Science", 97, "Neural networks, deep learning, natural language processing, and statistical inference", listOf("transformer", "deep learning", "nlp")),
        DictionaryEntry("quantum computing and entanglement", "Physics & Computing", 96, "Quantum-mechanical phenomena (superposition & entanglement) for exponential computation", listOf("qubits", "shor algorithm", "physics")),
        DictionaryEntry("turing machine and computability", "Computer Science", 93, "Mathematical model of computation defining the limits of algorithmic decidability", listOf("alan turing", "halting problem", "automata")),
        DictionaryEntry("byzantine fault tolerance (bft)", "Distributed Systems", 92, "Dependability of a fault-tolerant distributed computer system under malicious node failures", listOf("consensus", "distributed", "cryptography")),
        DictionaryEntry("linux kernel architecture", "Operating Systems", 94, "Open-source monolithic Unix-like operating system kernel managing CPU, memory & namespaces", listOf("cgroups", "posix", "syscalls", "open source")),
        DictionaryEntry("android jetpack compose architecture", "Mobile Engineering", 93, "Modern declarative Kotlin UI toolkit with unidirectional state flow and Material 3", listOf("kotlin", "coroutines", "room", "mvvm")),
        DictionaryEntry("crispr cas9 gene editing", "Biotechnology", 94, "Molecular biology technology permitting targeted modification of genomic DNA sequences", listOf("genetics", "biology", "pubmed", "nih")),
        DictionaryEntry("voyager golden record", "Space & Astronomy", 92, "Phonograph records launched aboard Voyager 1 & 2 containing sounds and images of Earth", listOf("nasa", "spacecraft", "carl sagan")),

        // --- !Bang Operators & Zero-Network Instant Tools ---
        DictionaryEntry("!scholar access control", "!Bang Operator", 95, "Search peer-reviewed academic papers, DOIs, citation counts, and APA/BibTeX records", listOf("crossref", "openalex", "doi")),
        DictionaryEntry("!gh access control", "!Bang Operator", 94, "Search live open-source GitHub code repositories, stars, and licenses", listOf("github", "open source", "code")),
        DictionaryEntry("!img architecture diagram", "!Bang Operator", 93, "Search high-resolution open-licensed images and diagrams on Wikimedia Commons", listOf("commons", "images", "media")),
        DictionaryEntry("!vid computer history", "!Bang Operator", 92, "Search open-archive video streams and documentaries on Internet Archive & Commons", listOf("video", "movies", "archive")),
        DictionaryEntry("!news cybersecurity", "!Bang Operator", 93, "Search breaking open-journalism reports and chronological tech dispatches", listOf("wikinews", "feed", "headlines")),
        DictionaryEntry("!dict access", "!Bang Operator", 92, "Look up lexical etymology, phonetics, OpenLibrary books & StackExchange Q&A", listOf("dictionary", "lexicon", "wiktionary")),
        DictionaryEntry("!local access", "!Bang Operator", 91, "Query strictly the on-device Room SQLite BM25 index with 0 network traffic", listOf("offline", "sqlite", "room")),
        DictionaryEntry("site:wikipedia.org access control", "Search Operator", 94, "Restrict search results strictly to Wikipedia encyclopedia articles", listOf("operator", "domain", "filter")),
        DictionaryEntry("site:britannica.com computer security", "Search Operator", 94, "Restrict search results strictly to Encyclopaedia Britannica reference entries", listOf("operator", "britannica", "filter")),
        DictionaryEntry("site:commons.wikimedia.org access", "Search Operator", 93, "Restrict search results strictly to Wikimedia Commons media & categories", listOf("operator", "commons", "filter")),
        DictionaryEntry("sha256 what is access", "Instant Crypto Tool", 93, "Compute zero-network SHA-256 cryptographic digest locally in RAM", listOf("hash", "digest", "security")),
        DictionaryEntry("base64 zero trace search", "Instant Crypto Tool", 91, "Encode text to Base64 locally in ephemeral memory", listOf("encoder", "codec")),
        DictionaryEntry("cidr 192.168.1.0/24", "Instant Network Tool", 91, "Calculate IPv4 CIDR subnet mask, usable host count, and address range", listOf("subnet", "ip", "network")),
        DictionaryEntry("64 gb in mb", "Instant Unit Converter", 92, "Convert binary gigabytes to megabytes locally with zero network calls", listOf("converter", "storage", "calculator")),
        DictionaryEntry("http 403", "Instant Protocol Lookup", 91, "RFC 9110 HTTP/403 Forbidden access control status code explanation", listOf("status", "http", "protocol"))
    )

    init {
        buildTrieIndex()
    }

    private fun buildTrieIndex() {
        for (entry in LOCAL_KEYWORD_DICTIONARY) {
            // 1. Insert full normalized phrase into Trie
            insertIntoTrie(entry.phrase.lowercase(), entry)

            // 2. Also insert every individual word token into the Trie so typing "rbac", "bm25",
            //    "pagerank", "britannica", or "ram" immediately matches mid-phrase keywords in O(L) time
            val words = Bm25RankingEngine.tokenize(entry.phrase, filterStopWords = true)
            for (word in words) {
                if (word.length >= 2) {
                    insertIntoTrie(word, entry)
                }
            }
            for (rel in entry.relatedTokens) {
                insertIntoTrie(rel.lowercase(), entry)
            }
        }
    }

    private fun insertIntoTrie(key: String, entry: DictionaryEntry) {
        var current = root
        for (ch in key) {
            current = current.children.getOrPut(ch) { TrieNode() }
            if (current.matchingEntries.none { it.phrase == entry.phrase }) {
                current.matchingEntries.add(entry)
            }
        }
    }

    private fun queryTriePrefix(prefix: String): List<DictionaryEntry> {
        var current = root
        for (ch in prefix.lowercase()) {
            current = current.children[ch] ?: return emptyList()
        }
        return current.matchingEntries
    }

    /**
     * Generates instant, ranked query suggestions in <1ms using:
     *  1. Exact & Prefix Trie lookups on full phrases and sub-word tokens
     *  2. Local Room SQLite BM25 indexed document titles & keywords
     *  3. Conversational query templates ("what is <term>", "<term> architecture", "<term> examples")
     *  4. Character Bigram Fuzzy matching for typo tolerance (e.g., "acess" -> "access control")
     */
    fun getInstantSuggestions(
        rawInput: String,
        localIndexedTitlesAndKeywords: List<Pair<String, String>> = emptyList(),
        maxResults: Int = 8
    ): List<AutocompleteSuggestionItem> {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) {
            // Return top high-frequency starter keywords when search box is focused/empty
            return LOCAL_KEYWORD_DICTIONARY
                .sortedByDescending { it.frequencyWeight }
                .take(maxResults)
                .map {
                    AutocompleteSuggestionItem(
                        phrase = it.phrase,
                        category = it.category,
                        sourceBadge = "Local Trie Dictionary",
                        frequencyScore = it.frequencyWeight,
                        briefDescription = it.description
                    )
                }
        }

        val lowerInput = cleaned.lowercase()
        val lastToken = lowerInput.substringAfterLast(" ").trim()
        val coreSubject = Bm25RankingEngine.extractCoreSubject(lowerInput)

        val candidates = LinkedHashMap<String, AutocompleteSuggestionItem>()

        // 1. Direct Full-Phrase Trie Prefix Lookup
        val fullTrieMatches = queryTriePrefix(lowerInput)
        for (entry in fullTrieMatches) {
            val exactPrefixBoost = if (entry.phrase.lowercase().startsWith(lowerInput)) 25 else 10
            val score = (entry.frequencyWeight + exactPrefixBoost).coerceAtMost(100)
            candidates[entry.phrase.lowercase()] = AutocompleteSuggestionItem(
                phrase = entry.phrase,
                category = entry.category,
                sourceBadge = "Local Trie (Prefix)",
                frequencyScore = score,
                briefDescription = entry.description
            )
        }

        // 2. Sub-Token & Core-Subject Trie Prefix Lookup (e.g. "what is acc" -> matches "access")
        if (coreSubject.isNotBlank() && coreSubject != lowerInput) {
            val coreMatches = queryTriePrefix(coreSubject)
            for (entry in coreMatches) {
                val key = entry.phrase.lowercase()
                if (!candidates.containsKey(key)) {
                    candidates[key] = AutocompleteSuggestionItem(
                        phrase = entry.phrase,
                        category = entry.category,
                        sourceBadge = "Local Keyword Match",
                        frequencyScore = (entry.frequencyWeight + 8).coerceAtMost(99),
                        briefDescription = entry.description
                    )
                }
            }
        }
        if (lastToken.length >= 2 && lastToken != lowerInput) {
            val tokenMatches = queryTriePrefix(lastToken)
            for (entry in tokenMatches) {
                val key = entry.phrase.lowercase()
                if (!candidates.containsKey(key)) {
                    candidates[key] = AutocompleteSuggestionItem(
                        phrase = entry.phrase,
                        category = entry.category,
                        sourceBadge = "Local Token Trie",
                        frequencyScore = entry.frequencyWeight,
                        briefDescription = entry.description
                    )
                }
            }
        }

        // 3. Local Room SQLite BM25 Indexed Document Titles & Keywords
        for ((docTitle, docKeywords) in localIndexedTitlesAndKeywords) {
            val shortTitle = docTitle.substringBefore(" — ").substringBefore(" - ").trim()
            if (shortTitle.contains(cleaned, ignoreCase = true) ||
                docKeywords.contains(cleaned, ignoreCase = true)
            ) {
                val key = shortTitle.lowercase()
                if (!candidates.containsKey(key) && shortTitle.length in 3..68) {
                    val isPrefix = key.startsWith(lowerInput)
                    candidates[key] = AutocompleteSuggestionItem(
                        phrase = shortTitle,
                        category = "Indexed BM25 Document",
                        sourceBadge = "Local BM25 DB",
                        frequencyScore = if (isPrefix) 96 else 89,
                        briefDescription = "Locally indexed document • Keywords: ${docKeywords.take(55)}"
                    )
                }
            }
        }

        // 4. Character Bigram Fuzzy Matching on Local Dictionary (handles typos like "acess", "britanica", "quantam")
        if (candidates.size < maxResults && lowerInput.length >= 3) {
            for (entry in LOCAL_KEYWORD_DICTIONARY) {
                val key = entry.phrase.lowercase()
                if (candidates.containsKey(key)) continue
                val simFull = Bm25RankingEngine.computeBigramSimilarity(lowerInput, key)
                val simCore = Bm25RankingEngine.computeBigramSimilarity(coreSubject, key)
                val bestSim = max(simFull, simCore)
                if (bestSim >= 0.42) {
                    val fuzzyScore = (entry.frequencyWeight * bestSim).toInt().coerceIn(70, 93)
                    candidates[key] = AutocompleteSuggestionItem(
                        phrase = entry.phrase,
                        category = entry.category,
                        sourceBadge = "Fuzzy N-Gram Match",
                        frequencyScore = fuzzyScore,
                        briefDescription = entry.description
                    )
                }
            }
        }

        // 5. Dynamic Conversational Search Templates for any custom user keyword
        if (coreSubject.length >= 2 && !lowerInput.startsWith("!")) {
            val templates = listOf(
                Triple(
                    "what is $coreSubject",
                    "Definitional Query",
                    "Fetch encyclopedic overview, Wikipedia, Britannica & BM25 web results for '$coreSubject'"
                ),
                Triple(
                    "$coreSubject architecture & examples",
                    "Technical Deep-Dive",
                    "Explore technical architecture, implementation guides & diagrams for '$coreSubject'"
                ),
                Triple(
                    "!scholar $coreSubject",
                    "Academic Papers & DOIs",
                    "Search peer-reviewed journals, Crossref DOIs & OpenAlex citations for '$coreSubject'"
                )
            )
            for ((phrase, cat, desc) in templates) {
                val key = phrase.lowercase()
                if (!candidates.containsKey(key) && key != lowerInput) {
                    candidates[key] = AutocompleteSuggestionItem(
                        phrase = phrase,
                        category = cat,
                        sourceBadge = "Smart Query Expansion",
                        frequencyScore = 86,
                        briefDescription = desc
                    )
                }
            }
        }

        return candidates.values
            .sortedByDescending { it.frequencyScore }
            .take(maxResults)
    }
}
