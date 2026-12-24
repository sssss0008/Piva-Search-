package com.example.data.local

object SeedIndexData {

    fun defaultSearchNodes(): List<SearchNodeEntity> = listOf(
        SearchNodeEntity(
            nodeId = "live_general_web_crawl",
            displayName = "Live Open-Web Search & Page Crawler",
            endpointHost = "html.duckduckgo.com",
            categoryScope = "ALL",
            enabled = true,
            weightMultiplier = 1.30,
            description = "Discovers real open-web pages for any query and live-crawls top websites to extract full query-focused answers, headings, and thumbnails."
        ),
        SearchNodeEntity(
            nodeId = "mediawiki_live",
            displayName = "Wikipedia & External Links API",
            endpointHost = "en.wikipedia.org",
            categoryScope = "ALL",
            enabled = true,
            weightMultiplier = 1.20,
            description = "Fetches live Wikipedia articles, Knowledge Graph panels, sitelinks, and 25+ verified external web citations."
        ),
        SearchNodeEntity(
            nodeId = "stackoverflow_technical",
            displayName = "StackOverflow Technical Q&A API",
            endpointHost = "api.stackexchange.com",
            categoryScope = "WEBSITES",
            enabled = true,
            weightMultiplier = 1.18,
            description = "Fetches live peer-voted StackOverflow questions, accepted answers, and verified developer solutions."
        ),
        SearchNodeEntity(
            nodeId = "arxiv_academic_preprints",
            displayName = "arXiv Open Academic Preprints API",
            endpointHost = "export.arxiv.org",
            categoryScope = "SCHOLAR",
            enabled = true,
            weightMultiplier = 1.18,
            description = "Fetches live arXiv scientific preprints, abstracts, authors, and open PDF links across CS, Physics, Math, and AI."
        ),
        SearchNodeEntity(
            nodeId = "wikimedia_britannica_hub",
            displayName = "Britannica, Wikimedia Sister & Global Encyclopedias",
            endpointHost = "britannica.com / wikidata.org",
            categoryScope = "WEBSITES",
            enabled = true,
            weightMultiplier = 1.22,
            description = "Queries Britannica, Wikidata, Wiktionary, Wikibooks, Wikisource, Wikiversity, Stanford, Gutenberg, Smithsonian, MIT & NASA portals."
        ),
        SearchNodeEntity(
            nodeId = "wikimedia_commons",
            displayName = "Wikimedia Commons Web & Media Grid",
            endpointHost = "commons.wikimedia.org",
            categoryScope = "ALL",
            enabled = true,
            weightMultiplier = 1.18,
            description = "Fetches Wikimedia Commons gallery & category website links plus high-resolution open-licensed photography and vector diagrams."
        ),
        SearchNodeEntity(
            nodeId = "duckduckgo_instant",
            displayName = "DuckDuckGo Instant Answer API",
            endpointHost = "api.duckduckgo.com",
            categoryScope = "WEBSITES",
            enabled = true,
            weightMultiplier = 1.20,
            description = "Zero-tracking instant web answers, official domains, and People Also Ask disambiguation."
        ),
        SearchNodeEntity(
            nodeId = "algolia_hn_web",
            displayName = "Algolia Open Web & Tech Index",
            endpointHost = "hn.algolia.com",
            categoryScope = "WEBSITES",
            enabled = true,
            weightMultiplier = 1.05,
            description = "Indexes external websites, engineering blogs, research papers, and live web discussions."
        ),
        SearchNodeEntity(
            nodeId = "internet_archive_media",
            displayName = "Internet Archive Video, Texts & Wayback",
            endpointHost = "archive.org",
            categoryScope = "VIDEOS",
            enabled = true,
            weightMultiplier = 1.12,
            description = "Open-source video streams, documentaries, digitized archival texts, and Wayback cached web snapshots."
        ),
        SearchNodeEntity(
            nodeId = "crossref_scholar_api",
            displayName = "Crossref Open Academic Scholar API",
            endpointHost = "api.crossref.org",
            categoryScope = "SCHOLAR",
            enabled = true,
            weightMultiplier = 1.15,
            description = "Searches peer-reviewed scientific journals, DOIs, citation counts, and APA/BibTeX records."
        ),
        SearchNodeEntity(
            nodeId = "github_open_source",
            displayName = "GitHub Public Code & Repositories API",
            endpointHost = "api.github.com",
            categoryScope = "CODE",
            enabled = true,
            weightMultiplier = 1.15,
            description = "Searches live open-source repositories, source packages, stars, and licenses."
        ),
        SearchNodeEntity(
            nodeId = "live_news_feed",
            displayName = "Wikinews & Live Chronological Web Feed",
            endpointHost = "en.wikinews.org",
            categoryScope = "NEWS",
            enabled = true,
            weightMultiplier = 1.10,
            description = "Fetches breaking open-journalism reports and real-time chronological tech & world dispatches."
        ),
        SearchNodeEntity(
            nodeId = "open_knowledge_lexicon",
            displayName = "Open Dictionary, Books & StackQ&A",
            endpointHost = "api.dictionaryapi.dev",
            categoryScope = "OPEN_DATA",
            enabled = true,
            weightMultiplier = 1.10,
            description = "Live lexical definitions, OpenLibrary books, and StackExchange technical Q&A."
        ),
        SearchNodeEntity(
            nodeId = "openalex_academic_graph",
            displayName = "OpenAlex 250M+ Global Research Graph",
            endpointHost = "api.openalex.org",
            categoryScope = "SCHOLAR",
            enabled = true,
            weightMultiplier = 1.18,
            description = "Queries OpenAlex's open catalog of 250M+ global scholarly works, open-access PDFs, citation graphs, and institutional authorities."
        ),
        SearchNodeEntity(
            nodeId = "reddit_community_web",
            displayName = "Reddit & Open Community Web Index",
            endpointHost = "www.reddit.com",
            categoryScope = "WEBSITES",
            enabled = true,
            weightMultiplier = 1.10,
            description = "Fetches real-world community discussions, peer-vetted technical solutions, and external web links shared across public forums."
        ),
        SearchNodeEntity(
            nodeId = "social_twitter_linkedin_hub",
            displayName = "Twitter (X), LinkedIn & Social Graph Aggregator",
            endpointHost = "x.com / linkedin.com / facebook.com",
            categoryScope = "WEBSITES",
            enabled = true,
            weightMultiplier = 1.24,
            description = "Aggregates public profiles, official organization pages, real-time posts, and community threads across X (Twitter), LinkedIn, Facebook, Mastodon, and Bluesky."
        ),
        SearchNodeEntity(
            nodeId = "global_gov_official_portals",
            displayName = "Global Governments, UN, WHO, World Bank & Official Offices Index",
            endpointHost = "un.org / who.int / worldbank.org / usa.gov / gov.uk / nepal.gov.np / india.gov.in / europa.eu",
            categoryScope = "WEBSITES",
            enabled = true,
            weightMultiplier = 1.30,
            description = "Queries all global governments (.gov, .gov.np, .gov.in, .gov.uk, canada.ca, gov.au, europa.eu, go.jp, bund.de, gov.sg), international organizations (UN, WHO, World Bank, IMF, UNESCO, WTO, OECD), and official offices."
        ),
        SearchNodeEntity(
            nodeId = "autonomous_multibot_crawler",
            displayName = "PivaBot Web Spider (PivaBot/3.0 Deep Crawler)",
            endpointHost = "pivabot-crawler/v3.0",
            categoryScope = "ALL",
            enabled = true,
            weightMultiplier = 1.28,
            description = "Dispatches PivaBot/3.0 to concurrently crawl global governments, international organizations, news outlets, social portals, tech docs, and encyclopedias across the open web."
        ),
        SearchNodeEntity(
            nodeId = "local_bm25_index",
            displayName = "Piva Search Local BM25 Index",
            endpointHost = "localhost/room-sqlite",
            categoryScope = "ALL",
            enabled = true,
            weightMultiplier = 1.18,
            description = "On-device public web document index of global reference, government, organization, news, and technical websites."
        )
    )

    fun seedDocuments(): List<IndexedDocumentEntity> = listOf(
        // --- WIKIPEDIA ENCYCLOPEDIA WEBSITES ---
        IndexedDocumentEntity(
            url = "https://en.wikipedia.org/wiki/Access_control",
            title = "Access Control — What is Access in Computing & Security (Wikipedia)",
            domain = "en.wikipedia.org",
            snippet = "In physical security and information security, access control (AC) is the selective restriction of access to a place or other computing resource, encompassing authentication, authorization, and audit (AAA).",
            keywords = "what is access, access control, wikipedia, authentication, authorization, security, permissions, iam, zero trust",
            category = "WEBSITE",
            sourceNode = "Wikipedia Live API",
            domainAuthority = 0.97
        ),
        IndexedDocumentEntity(
            url = "https://en.wikipedia.org/wiki/Open_access",
            title = "Open Access (OA) — Free Global Access to Research & Literature (Wikipedia)",
            domain = "en.wikipedia.org",
            snippet = "Open access (OA) is a set of principles and a range of practices through which research outputs are distributed online, free of access charges or other barriers.",
            keywords = "what is access, open access, wikipedia, research, academic publishing, creative commons, open data, science",
            category = "WEBSITE",
            sourceNode = "Wikipedia Live API",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://en.wikipedia.org/wiki/Microsoft_Access",
            title = "Microsoft Access — Relational Database Management System (Wikipedia)",
            domain = "en.wikipedia.org",
            snippet = "Microsoft Access is a database management system (DBMS) from Microsoft that combines the relational Access Database Engine (ACE) with a graphical user interface and software-development tools.",
            keywords = "what is access, microsoft access, wikipedia, database, rdbms, sql, jet engine, office",
            category = "WEBSITE",
            sourceNode = "Wikipedia Live API",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://en.wikipedia.org/wiki/Random-access_memory",
            title = "Random-Access Memory (RAM) & Direct Memory Access Architecture (Wikipedia)",
            domain = "en.wikipedia.org",
            snippet = "Random-access memory (RAM) is a form of electronic computer memory that can be read and changed in any order, typically used to store working data and machine code in constant access time.",
            keywords = "what is access, random access memory, ram, direct memory access, dma, computer architecture, wikipedia",
            category = "WEBSITE",
            sourceNode = "Wikipedia Live API",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://en.wikipedia.org/wiki/Internet_access",
            title = "Internet Access — Broadband, Fiber, Wireless & Global Connectivity (Wikipedia)",
            domain = "en.wikipedia.org",
            snippet = "Internet access is the ability of individuals and organizations to connect to the Internet using computer terminals, computers, and mobile devices, and to access services such as the World Wide Web.",
            keywords = "what is access, internet access, broadband, ISP, network access, protocols, TCP/IP, wikipedia",
            category = "WEBSITE",
            sourceNode = "Wikipedia Live API",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://en.wikipedia.org/wiki/Telecommunications_network",
            title = "Radio Access Network (RAN) & Multiple Access Protocols (FDMA, TDMA, CDMA, OFDMA) — Wikipedia",
            domain = "en.wikipedia.org",
            snippet = "In telecommunications, channel access methods and Radio Access Networks (RAN) allow multiple terminals to connect over shared physical media using FDMA, TDMA, CDMA, and 5G OFDMA.",
            keywords = "what is access, radio access network, channel access, multiple access, telecommunications, 5g, wikipedia",
            category = "WEBSITE",
            sourceNode = "Wikipedia Live API",
            domainAuthority = 0.94
        ),
        IndexedDocumentEntity(
            url = "https://en.wikipedia.org/wiki/Zero_trust_security_model",
            title = "Zero Trust Security Model & Least-Privilege Access Architecture (Wikipedia)",
            domain = "en.wikipedia.org",
            snippet = "Zero trust is a cybersecurity paradigm focused on resource protection and the premise that trust is never granted implicitly but must be continually evaluated per access request.",
            keywords = "what is access, zero trust, zero trust architecture, cybersecurity, authentication, access policy, wikipedia",
            category = "WEBSITE",
            sourceNode = "Wikipedia Live API",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://en.wikipedia.org/wiki/Information_retrieval",
            title = "Information Retrieval & Okapi BM25 Search Engine Ranking (Wikipedia)",
            domain = "en.wikipedia.org",
            snippet = "Information retrieval (IR) in computing and information science is the task of identifying and retrieving relevant documents from massive web indexes using inverted files and BM25 scoring.",
            keywords = "search engine, information retrieval, bm25, ranking algorithm, inverted index, wikipedia, what is access",
            category = "WEBSITE",
            sourceNode = "Wikipedia Live API",
            domainAuthority = 0.95
        ),

        // --- ENCYCLOPAEDIA BRITANNICA WEBSITES ---
        IndexedDocumentEntity(
            url = "https://www.britannica.com/technology/computer-security",
            title = "Computer Security & Access Control Systems — Encyclopaedia Britannica",
            domain = "britannica.com",
            snippet = "Encyclopaedia Britannica reference article on computer security, access control matrices, cryptographic authentication, firewalls, and protection of information assets.",
            keywords = "what is access, access control, britannica, computer security, cybersecurity, encryption, authentication, encyclopedia",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.98
        ),
        IndexedDocumentEntity(
            url = "https://www.britannica.com/technology/database",
            title = "Database Management System (DBMS) & Data Access Architecture — Encyclopaedia Britannica",
            domain = "britannica.com",
            snippet = "Encyclopaedia Britannica comprehensive guide to relational databases, SQL query access paths, B-tree indexing, Microsoft Access, and distributed data storage systems.",
            keywords = "what is access, database, dbms, microsoft access, sql, data access, britannica, encyclopedia",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.98
        ),
        IndexedDocumentEntity(
            url = "https://www.britannica.com/technology/Internet",
            title = "Internet & World Wide Web Access Architecture — Encyclopaedia Britannica",
            domain = "britannica.com",
            snippet = "Fact-checked Britannica encyclopedia history and technical architecture of the Internet, packet routing, broadband access networks, HTTP, and DNS.",
            keywords = "what is access, internet access, world wide web, networking, tcp/ip, britannica, encyclopedia",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.98
        ),
        IndexedDocumentEntity(
            url = "https://www.britannica.com/science/computer-science",
            title = "Computer Science: Memory Access, Algorithms & Information Systems — Encyclopaedia Britannica",
            domain = "britannica.com",
            snippet = "Britannica scholarly overview of computer science fundamentals, random-access memory hierarchies, operating system kernel access modes, and distributed systems.",
            keywords = "what is access, computer science, memory access, operating system, algorithms, britannica, encyclopedia",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.97
        ),
        IndexedDocumentEntity(
            url = "https://www.britannica.com/topic/cryptography",
            title = "Cryptography, Zero-Knowledge Proofs & Secure Access Protocols — Encyclopaedia Britannica",
            domain = "britannica.com",
            snippet = "Explore public-key cryptography, digital signatures, TLS key exchange, and cryptographic access verification in Encyclopaedia Britannica.",
            keywords = "what is access, cryptography, zero knowledge, security, encryption, tls, britannica, encyclopedia",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.97
        ),
        IndexedDocumentEntity(
            url = "https://www.britannica.com/technology/artificial-intelligence",
            title = "Artificial Intelligence, Machine Learning & Neural Search — Encyclopaedia Britannica",
            domain = "britannica.com",
            snippet = "Encyclopaedia Britannica authoritative guide to artificial intelligence, natural language processing, reasoning systems, and open knowledge graphs.",
            keywords = "artificial intelligence, machine learning, search engine, knowledge graph, britannica, encyclopedia",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.97
        ),
        IndexedDocumentEntity(
            url = "https://www.britannica.com/technology/telecommunication",
            title = "Telecommunication Networks & Wireless Multiple-Access Systems — Encyclopaedia Britannica",
            domain = "britannica.com",
            snippet = "Britannica engineering encyclopedia entry on optical fiber access, cellular radio access networks, satellite links, and information theory.",
            keywords = "what is access, telecommunication, wireless access, fiber optics, networking, britannica, encyclopedia",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.96
        ),

        // --- WIKIMEDIA COMMONS WEBSITES & MEDIA GALLERIES ---
        IndexedDocumentEntity(
            url = "https://commons.wikimedia.org/wiki/Category:Access_control",
            title = "Category:Access Control — Wikimedia Commons Media & Architecture Diagrams",
            domain = "commons.wikimedia.org",
            snippet = "Wikimedia Commons open-licensed gallery of physical and logical access control systems, biometric readers, RBAC flowcharts, and security schematics.",
            keywords = "what is access, access control, wikimedia commons, diagrams, security, biometrics, authentication, media",
            category = "WEBSITE",
            sourceNode = "Wikimedia Commons",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://commons.wikimedia.org/wiki/Category:Computer_security",
            title = "Category:Computer Security & Network Access — Wikimedia Commons Repository",
            domain = "commons.wikimedia.org",
            snippet = "Curated collection of Creative Commons SVG network topologies, TLS handshakes, zero-trust access gateways, and cryptographic diagrams on Wikimedia Commons.",
            keywords = "what is access, computer security, wikimedia commons, cybersecurity, network diagrams, zero trust",
            category = "WEBSITE",
            sourceNode = "Wikimedia Commons",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://commons.wikimedia.org/wiki/Category:Computer_architecture",
            title = "Category:Computer Architecture & Memory Access — Wikimedia Commons",
            domain = "commons.wikimedia.org",
            snippet = "High-resolution hardware photographs and block diagrams of CPU cache hierarchies, RAM memory access buses, and DMA controllers on Wikimedia Commons.",
            keywords = "what is access, computer architecture, memory access, ram, cpu, wikimedia commons, hardware",
            category = "WEBSITE",
            sourceNode = "Wikimedia Commons",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://commons.wikimedia.org/wiki/Category:Open_access",
            title = "Category:Open Access & Free Knowledge Movement — Wikimedia Commons",
            domain = "commons.wikimedia.org",
            snippet = "Official Open Access logos, scientific publishing infographics, documentary media, and Creative Commons educational files on Wikimedia Commons.",
            keywords = "what is access, open access, wikimedia commons, creative commons, research, open science",
            category = "WEBSITE",
            sourceNode = "Wikimedia Commons",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://commons.wikimedia.org/wiki/Main_Page",
            title = "Wikimedia Commons — 100+ Million Freely Usable Media Files & Educational Galleries",
            domain = "commons.wikimedia.org",
            snippet = "Wikimedia Commons is the world's largest open media repository of public-domain and Creative Commons photographs, scientific diagrams, audio recordings, and video files.",
            keywords = "wikimedia commons, open media, images, videos, encyclopedia, wikipedia, what is access",
            category = "WEBSITE",
            sourceNode = "Wikimedia Commons",
            domainAuthority = 0.97
        ),

        // --- WIKIDATA, WIKTIONARY, WIKIBOOKS, WIKIVERSITY & WIKISOURCE ---
        IndexedDocumentEntity(
            url = "https://www.wikidata.org/wiki/Q231986",
            title = "Access Control (Q231986) — Wikidata Structured Knowledge Graph Entity",
            domain = "wikidata.org",
            snippet = "Structured knowledge graph entry Q231986 for Access Control, linking multilingual Wikipedia pages, Britannica identifiers, Library of Congress authorities, and subclasses.",
            keywords = "what is access, access control, wikidata, knowledge graph, ontology, britannica, wikipedia",
            category = "WEBSITE",
            sourceNode = "Wikimedia Sister Portals",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://en.wiktionary.org/wiki/access",
            title = "access — Etymology, Pronunciation, Noun/Verb Definitions & Translations (Wiktionary)",
            domain = "en.wiktionary.org",
            snippet = "From Old French acces, from Latin accessus ('an approaching, entrance'). Full lexical entry for 'access' as a noun and transitive verb across computing, law, and linguistics.",
            keywords = "what is access, access definition, etymology, wiktionary, dictionary, lexicon, meaning",
            category = "WEBSITE",
            sourceNode = "Wikimedia Sister Portals",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://en.wikibooks.org/wiki/Operating_System_Design/Security/Access_Control",
            title = "Operating System Design: Security & Access Control Matrices — Wikibooks Open Textbook",
            domain = "en.wikibooks.org",
            snippet = "Open textbook chapter detailing Access Control Lists (ACLs), Capability-Based Security, Protection Rings, and Bell-LaPadula / Biba Mandatory Access Control models.",
            keywords = "what is access, access control, wikibooks, operating system, acl, capabilities, security textbook",
            category = "WEBSITE",
            sourceNode = "Wikimedia Sister Portals",
            domainAuthority = 0.94
        ),
        IndexedDocumentEntity(
            url = "https://en.wikiversity.org/wiki/Information_Security",
            title = "Information Security & Access Governance Course — Wikiversity Open Learning",
            domain = "en.wikiversity.org",
            snippet = "Free university-level open course on Information Security, Identity and Access Management (IAM), OAuth 2.0, Kerberos, and cryptographic access tokens.",
            keywords = "what is access, information security, iam, wikiversity, course, oauth, cybersecurity",
            category = "WEBSITE",
            sourceNode = "Wikimedia Sister Portals",
            domainAuthority = 0.93
        ),
        IndexedDocumentEntity(
            url = "https://en.wikisource.org/wiki/Portal:Technology",
            title = "Portal:Technology & Primary Scientific Treatises — Wikisource Free Library",
            domain = "en.wikisource.org",
            snippet = "Primary historical manuscripts, RFC standards, foundational computing papers, and public-domain technical encyclopedias hosted on Wikisource.",
            keywords = "what is access, technology, wikisource, primary sources, library, computing history",
            category = "WEBSITE",
            sourceNode = "Wikimedia Sister Portals",
            domainAuthority = 0.93
        ),

        // --- INTERNET ARCHIVE, PROJECT GUTENBERG, STANFORD, SMITHSONIAN, MIT, NASA, OXFORD & MDN ---
        IndexedDocumentEntity(
            url = "https://archive.org/details/texts",
            title = "Internet Archive Digital Library — 40+ Million Free Books, Texts & Web Snapshots",
            domain = "archive.org",
            snippet = "Non-profit digital library offering universal access to millions of digitized books, historical manuals, academic journals, audio, movies, and the Wayback Machine.",
            keywords = "what is access, internet archive, universal access to all knowledge, books, wayback machine, open library",
            category = "WEBSITE",
            sourceNode = "Internet Archive Texts",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://www.gutenberg.org/",
            title = "Project Gutenberg — 70,000+ Free Public-Domain eBooks & Classic Literature",
            domain = "gutenberg.org",
            snippet = "Project Gutenberg is the oldest digital library of free eBooks, providing open and unrestricted access to the world's great literature and reference works.",
            keywords = "what is access, project gutenberg, free ebooks, open access books, literature, encyclopedia",
            category = "WEBSITE",
            sourceNode = "Internet Archive Texts",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://plato.stanford.edu/entries/computing-history/",
            title = "The Modern History of Computing & Universal Information Access — Stanford Encyclopedia",
            domain = "plato.stanford.edu",
            snippet = "Peer-reviewed academic encyclopedia entry published by Stanford University tracing stored-program computers, random-access memory, and global network access.",
            keywords = "what is access, stanford encyclopedia, computing history, philosophy of information, academic reference",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://www.worldhistory.org/",
            title = "World History Encyclopedia — Peer-Reviewed Historical Reference & Timelines",
            domain = "worldhistory.org",
            snippet = "Open-access non-profit historical encyclopedia featuring peer-reviewed articles, primary sources, high-resolution maps, and timelines of human civilization.",
            keywords = "world history encyclopedia, history, reference, britannica, wikipedia, what is access",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.94
        ),
        IndexedDocumentEntity(
            url = "https://www.si.edu/openaccess",
            title = "Smithsonian Open Access — 4.5 Million 2D & 3D Museum Collection Records",
            domain = "si.edu",
            snippet = "Smithsonian Institution's Open Access portal granting CC0 public-domain access to millions of digitized science, history, art, and engineering artifacts.",
            keywords = "what is access, smithsonian open access, museum, science, history, cc0, reference",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://ocw.mit.edu/courses/6-858-computer-systems-security-fall-2014/",
            title = "MIT OpenCourseWare 6.858: Computer Systems Security & Access Isolation",
            domain = "ocw.mit.edu",
            snippet = "MIT OpenCourseWare full lecture notes, lab assignments, and papers on privilege separation, capability access control, web security, and network defenses.",
            keywords = "what is access, mit opencourseware, computer security, access control, university course, edu",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.97
        ),
        IndexedDocumentEntity(
            url = "https://csrc.nist.gov/projects/access-control-policy-tool",
            title = "NIST Computer Security Resource Center — Access Control (RBAC & ABAC) Standards",
            domain = "csrc.nist.gov",
            snippet = "U.S. National Institute of Standards and Technology (NIST) Special Publications on Role-Based Access Control (RBAC), Attribute-Based Access Control (ABAC), and Zero Trust (SP 800-207).",
            keywords = "what is access, nist, access control, rbac, abac, sp 800-207, zero trust, government standard",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.97
        ),
        IndexedDocumentEntity(
            url = "https://ntrs.nasa.gov/",
            title = "NASA Technical Reports Server (NTRS) — Open Aerospace & Computing Research",
            domain = "ntrs.nasa.gov",
            snippet = "Public access repository of NASA peer-reviewed scientific and technical information (STI), telemetry data architectures, and mission engineering papers.",
            keywords = "what is access, nasa, technical reports, open science, aerospace, engineering, gov",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://www.ncbi.nlm.nih.gov/pmc/",
            title = "PubMed Central (PMC) — NIH Free Full-Text Biomedical & Life Sciences Archive",
            domain = "ncbi.nlm.nih.gov",
            snippet = "PubMed Central is a free full-text archive of biomedical and life sciences journal literature at the U.S. National Institutes of Health's National Library of Medicine.",
            keywords = "what is access, open access, pubmed, nih, ncbi, medical encyclopedia, scientific papers",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://www.oxfordreference.com/",
            title = "Oxford Reference — Oxford University Press Dictionaries & Companion Encyclopedias",
            domain = "oxfordreference.com",
            snippet = "Over 2 million digitized entries across Oxford University Press's subject dictionaries, companions, and encyclopedias spanning computing, law, science, and humanities.",
            keywords = "what is access, oxford reference, oxford dictionary, encyclopedia, britannica, definitions",
            category = "WEBSITE",
            sourceNode = "Britannica & Encyclopedias",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://support.microsoft.com/en-us/office/what-is-access-94932806-1b95-4c89-8081-a1c5f9b4d4f1",
            title = "What is Microsoft Access? Relational Database Management System (Microsoft Docs)",
            domain = "support.microsoft.com",
            snippet = "Microsoft Access is an information management tool and relational database management system (RDBMS) that combines the relational Jet/ACE Database Engine with a graphical user interface and software-development tools.",
            keywords = "what is access, microsoft access, database, rdbms, sql, tables, queries, forms, office 365",
            category = "WEBSITE",
            sourceNode = "Local Room SQLite BM25 Index",
            domainAuthority = 0.95
        ),
        IndexedDocumentEntity(
            url = "https://developer.mozilla.org/en-US/docs/Web/HTTP/CORS",
            title = "Cross-Origin Resource Sharing (CORS) & HTTP Access Control — MDN Web Docs",
            domain = "developer.mozilla.org",
            snippet = "Cross-Origin Resource Sharing (CORS) is an HTTP-header based mechanism that allows a server to indicate any origins (domain, scheme, or port) other than its own from which a browser should permit loading resources.",
            keywords = "what is access, http access control, cors, access-control-allow-origin, web security, mdn",
            category = "WEBSITE",
            sourceNode = "Local Room SQLite BM25 Index",
            domainAuthority = 0.97
        ),
        IndexedDocumentEntity(
            url = "https://www.w3.org/WAI/fundamentals/accessibility-intro/",
            title = "Introduction to Web Accessibility & Universal Access — W3C WAI",
            domain = "w3.org",
            snippet = "Web accessibility means that websites, tools, and technologies are designed and developed so that people with disabilities can use them, ensuring universal access to information on the internet.",
            keywords = "what is access, web accessibility, universal access, w3c, wai, aria, inclusive design",
            category = "WEBSITE",
            sourceNode = "Local Room SQLite BM25 Index",
            domainAuthority = 0.96
        ),
        IndexedDocumentEntity(
            url = "https://www.cloudflare.com/learning/access-management/what-is-access-control/",
            title = "What is Access Control? RBAC, ABAC, DAC & MAC Explained — Cloudflare Learning",
            domain = "cloudflare.com",
            snippet = "Access control is a security technique that regulates who or what can view or use resources in a computing environment. Learn how Role-Based Access Control (RBAC) and Zero-Trust Network Access (ZTNA) work.",
            keywords = "what is access, access management, rbac, abac, zero trust network access, ztna, cybersecurity",
            category = "WEBSITE",
            sourceNode = "Local Room SQLite BM25 Index",
            domainAuthority = 0.94
        ),
        IndexedDocumentEntity(
            url = "https://eff.org/issues/privacy",
            title = "Electronic Frontier Foundation — Digital Privacy & Zero-Tracking Open Web",
            domain = "eff.org",
            snippet = "Defending digital privacy, encrypted communications, open access to public knowledge, and freedom from behavioral surveillance across the internet.",
            keywords = "privacy, zero tracking, eff, surveillance, encryption, search privacy, what is access",
            category = "WEBSITE",
            sourceNode = "Local Room SQLite BM25 Index",
            domainAuthority = 0.95
        )
    )
}
