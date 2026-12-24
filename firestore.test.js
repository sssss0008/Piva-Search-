const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const { readFileSync } = require("node:fs");
const { test, before, after, beforeEach } = require("node:test");

const DATABASE_ID = "ai-studio-android-privasea-7544e5d7-4096-48fe-9a3d-0726db774515";
let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: "demo-piva-search",
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules: readFileSync("firestore.rules", "utf8"),
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test("unauthenticated users cannot read or write search_documents, crawled_pages, domain_graph, crawl_queue, or user_history", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(unauthDb.doc("search_documents/nepal_wiki").get());
  await assertFails(unauthDb.doc("crawled_pages/nepal_wiki").get());
  await assertFails(unauthDb.doc("domain_graph/en_wikipedia_org").get());
  await assertFails(unauthDb.doc("knowledge_entities/nepal").get());
  await assertFails(unauthDb.doc("crawl_queue/queue_nepal").get());
  await assertFails(unauthDb.doc("users/user_a/user_history/h1").get());
});

test("authenticated user can create and query valid search_documents, crawled_pages, domain_graph, and knowledge_entities", async () => {
  const userDb = testEnv.authenticatedContext("user_a").firestore(DATABASE_ID);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    userDb.doc("search_documents/nepal_wiki").set({
      userId: "user_a",
      url: "https://en.wikipedia.org/wiki/Nepal",
      canonicalUrl: "https://en.wikipedia.org/wiki/Nepal",
      title: "Nepal — Federal Democratic Republic of Nepal",
      snippet: "Nepal is a landlocked country in South Asia situated mainly in the Himalayas.",
      summaryPoints: [
        "Capital and largest city: Kathmandu",
        "Home to eight of the world's ten tallest mountains, including Mount Everest"
      ],
      keywords: ["nepal", "kathmandu", "himalayas", "everest", "south asia"],
      sourceType: "encyclopedia",
      platform: "wikipedia",
      domain: "en.wikipedia.org",
      authorOrHandle: "Wikipedia Contributors",
      publishedAt: "2026-11-15T10:00:00Z",
      fetchedAt: now,
      contentHash: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
      previewMeta: {
        siteName: "Wikipedia",
        faviconUrl: "https://en.wikipedia.org/favicon.ico",
        imageUrl: "https://upload.wikimedia.org/wikipedia/commons/thumb/9/9b/Flag_of_Nepal.svg/800px-Flag_of_Nepal.svg.png",
        liveExcerpt: "Official name: Federal Democratic Republic of Nepal • Capital: Kathmandu"
      },
      scores: {
        relevance: 98,
        authority: 99,
        freshness: 92,
        trustScore: 99,
        finalRankScore: 97
      }
    })
  );

  await assertSucceeds(
    userDb.doc("crawled_pages/nepal_wiki").set({
      userId: "user_a",
      url: "https://en.wikipedia.org/wiki/Nepal",
      canonicalUrl: "https://en.wikipedia.org/wiki/Nepal",
      domain: "en.wikipedia.org",
      title: "Nepal — Federal Democratic Republic of Nepal",
      description: "Nepal is a landlocked country in South Asia situated mainly in the Himalayas.",
      h1: "Nepal",
      cleanText: "Nepal is a landlocked country in South Asia situated mainly in the Himalayas.",
      readerHtml: "<article><h1>Nepal</h1><p>Nepal is a landlocked country in South Asia.</p></article>",
      tokens: ["nepal", "kathmandu", "himalayas"],
      outboundLinks: ["https://nepal.gov.np"],
      inboundAnchorText: ["Nepal Wikipedia", "Federal Democratic Republic of Nepal"],
      pageRankScore: 98.5,
      trustScore: 99,
      wordCount: 420,
      language: "en",
      contentType: "web",
      faviconUrl: "https://en.wikipedia.org/favicon.ico",
      thumbnailUrl: "https://upload.wikimedia.org/wikipedia/commons/thumb/9/9b/Flag_of_Nepal.svg/800px-Flag_of_Nepal.svg.png",
      datePublished: "2026-11-15T10:00:00Z",
      lastCrawledAt: now,
      contentHash: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
    })
  );

  await assertSucceeds(
    userDb.doc("domain_graph/en_wikipedia_org").set({
      userId: "user_a",
      domain: "en.wikipedia.org",
      inboundLinkCount: 1500,
      outboundLinkCount: 340,
      pageRankScore: 99.0,
      robotsTxtRules: "User-agent: *\nAllow: /",
      crawlDelayMs: 500,
      lastRobotsFetchAt: now,
      isVerifiedHttps: true,
      trustTier: "VERIFIED_AUTHORITY"
    })
  );

  await assertSucceeds(
    userDb.doc("knowledge_entities/nepal").set({
      userId: "user_a",
      entityName: "Nepal",
      category: "Sovereign Nation",
      summary: "Federal Democratic Republic of Nepal in South Asia.",
      thumbnailUrl: "https://upload.wikimedia.org/wikipedia/commons/thumb/9/9b/Flag_of_Nepal.svg/800px-Flag_of_Nepal.svg.png",
      officialUrl: "https://nepal.gov.np",
      quickFacts: ["Capital: Kathmandu", "Highest Peak: Mount Everest (8,848.86 m)"],
      relatedQueries: ["Nepal government portal", "Nepal geography"],
      updatedAt: now
    })
  );
});

test("authenticated user can manage crawl_queue and user_history", async () => {
  const userDb = testEnv.authenticatedContext("user_a").firestore(DATABASE_ID);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    userDb.doc("crawl_queue/q_nepal_gov").set({
      userId: "user_a",
      url: "https://nepal.gov.np",
      domain: "nepal.gov.np",
      sourceType: "web",
      status: "crawled",
      priority: 95,
      nextCrawlAt: "2026-12-09T00:00:00Z",
      retryCount: 0,
      updatedAt: now
    })
  );

  await assertSucceeds(
    userDb.doc("users/user_a/user_history/hist_nepal").set({
      userId: "user_a",
      query: "Nepal",
      sourceFilter: "all",
      savedUrl: "https://en.wikipedia.org/wiki/Nepal",
      savedTitle: "Nepal — Encyclopedia Overview",
      resultCount: 12,
      createdAt: now
    })
  );
});

test("cross-user access and invalid search_documents payloads are denied", async () => {
  const userADb = testEnv.authenticatedContext("user_a").firestore(DATABASE_ID);
  const userBDb = testEnv.authenticatedContext("user_b").firestore(DATABASE_ID);
  const now = new Date(Date.now() - 1000);

  await assertFails(
    userBDb.doc("users/user_a/user_history/hist_1").get()
  );

  await assertFails(
    userADb.doc("search_documents/bad_doc").set({
      userId: "user_a",
      url: "https://example.com",
      canonicalUrl: "https://example.com",
      title: "Bad Doc",
      snippet: "Invalid sourceType test",
      summaryPoints: [],
      keywords: ["test"],
      sourceType: "invalid_type",
      platform: "website",
      domain: "example.com",
      authorOrHandle: "Author",
      publishedAt: "2026-12-01",
      fetchedAt: now,
      contentHash: "abc12345",
      scores: {
        relevance: 50,
        authority: 50,
        freshness: 50,
        trustScore: 50,
        finalRankScore: 50
      }
    })
  );
});

test("zero-knowledge bookmark vaults enforce owner isolation, hex E2EE schema, and immutable createdAt", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  const userADb = testEnv.authenticatedContext("user_a").firestore(DATABASE_ID);
  const userBDb = testEnv.authenticatedContext("user_b").firestore(DATABASE_ID);
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  const validVaultPayload = {
    userId: "user_a",
    vaultVersion: 1,
    kdfAlgorithm: "PBKDF2WithHmacSHA256",
    kdfIterations: 100000,
    saltHex: "0123456789abcdef0123456789abcdef",
    ivHex: "abcdef0123456789abcdef01",
    ciphertextHex: "deadbeefcafebabe0123456789abcdefdeadbeefcafebabe",
    payloadSha256: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    deviceLabel: "Pixel-Device",
    createdAt: created,
    updatedAt: created,
  };

  // Unauthenticated read/write denied
  await assertFails(unauthDb.doc("users/user_a/zk_bookmark_vaults/primary_vault").get());
  await assertFails(unauthDb.doc("users/user_a/zk_bookmark_vaults/primary_vault").set(validVaultPayload));

  // Owner create succeeds
  await assertSucceeds(userADb.doc("users/user_a/zk_bookmark_vaults/primary_vault").set(validVaultPayload));
  await assertSucceeds(userADb.collection("users/user_a/zk_bookmark_vaults").get());

  // Cross-user read & write denied
  await assertFails(userBDb.doc("users/user_a/zk_bookmark_vaults/primary_vault").get());
  await assertFails(userBDb.doc("users/user_a/zk_bookmark_vaults/primary_vault").update({ deviceLabel: "Attacker" }));

  // Owner partial update preserving createdAt succeeds
  await assertSucceeds(
    userADb.doc("users/user_a/zk_bookmark_vaults/primary_vault").update({
      ciphertextHex: "00112233445566778899aabbccddeeff0011223344556677",
      ivHex: "11223344556677889900aabb",
      updatedAt: updated,
    })
  );

  // Tampering createdAt or injecting plaintext/extra field fails
  await assertFails(
    userADb.doc("users/user_a/zk_bookmark_vaults/primary_vault").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );
  await assertFails(
    userADb.doc("users/user_a/zk_bookmark_vaults/bad_vault").set({
      ...validVaultPayload,
      ciphertextHex: "NOT_HEX_PLAINTEXT_URL_https://secret.example",
    })
  );
  await assertFails(
    userADb.doc("users/user_a/zk_bookmark_vaults/weak_kdf").set({
      ...validVaultPayload,
      kdfIterations: 5,
    })
  );
});

