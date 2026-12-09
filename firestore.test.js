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

test("unauthenticated users cannot read or write search_documents, crawl_queue, or user_history", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(unauthDb.doc("search_documents/nepal_wiki").get());
  await assertFails(unauthDb.doc("crawl_queue/queue_nepal").get());
  await assertFails(unauthDb.doc("users/user_a/user_history/h1").get());
});

test("authenticated user can create and query valid search_documents with optional placeMeta and previewMeta", async () => {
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
    userDb.collection("search_documents").where("userId", "==", "user_a").get()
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

  // Invalid sourceType ("invalid_type") must be rejected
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
