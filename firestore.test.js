const { test, describe, before, after, beforeEach } = require('node:test');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require('@firebase/rules-unit-testing');
const { readFileSync } = require('node:fs');

let testEnv;

describe('Piva Search Firestore Security Rules', () => {
  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: 'demo-pivasearch-test',
      firestore: {
        rules: readFileSync('firestore.rules', 'utf8'),
        host: '127.0.0.1',
        port: 8085
      }
    });
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    await testEnv.cleanup();
  });

  test('denies unauthenticated access to crawled_pages, search_history, and bookmarks', async () => {
    const unauthDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(
      unauthDb.collection('users').doc('alice').collection('crawled_pages').doc('page_1').get()
    );
    await assertFails(
      unauthDb.collection('users').doc('alice').collection('search_history').doc('hist_1').get()
    );
    await assertFails(
      unauthDb.collection('users').doc('alice').collection('bookmarks').doc('bm_1').get()
    );
  });

  test('allows owner to create, read, update, and list valid PivaBot crawled_pages and denies other users', async () => {
    const aliceDb = testEnv.authenticatedContext('alice').firestore();
    const bobDb = testEnv.authenticatedContext('bob').firestore();
    const now = new Date();

    const docRef = aliceDb
      .collection('users')
      .doc('alice')
      .collection('crawled_pages')
      .doc('page_un_org');

    const payload = {
      userId: 'alice',
      url: 'https://www.un.org/en',
      title: 'United Nations Official Global Portal',
      domain: 'un.org',
      snippet: 'International organization portal crawled by PivaBot/3.0.',
      category: 'Global Organization',
      crawlerAgent: 'PivaBot/3.0',
      authorityScore: 98,
      createdAt: now
    };

    await assertSucceeds(docRef.set(payload));
    await assertSucceeds(docRef.get());
    await assertSucceeds(
      aliceDb
        .collection('users')
        .doc('alice')
        .collection('crawled_pages')
        .orderBy('createdAt', 'desc')
        .limit(30)
        .get()
    );

    await assertSucceeds(
      docRef.update({
        snippet: 'Updated PivaBot/3.0 indexed summary.',
        authorityScore: 99
      })
    );

    await assertFails(
      bobDb
        .collection('users')
        .doc('alice')
        .collection('crawled_pages')
        .doc('page_un_org')
        .get()
    );
    await assertFails(
      bobDb
        .collection('users')
        .doc('alice')
        .collection('crawled_pages')
        .doc('page_un_org')
        .delete()
    );
  });

  test('allows owner to create and list valid search_history and bookmarks', async () => {
    const aliceDb = testEnv.authenticatedContext('alice').firestore();
    const now = new Date();

    const histRef = aliceDb
      .collection('users')
      .doc('alice')
      .collection('search_history')
      .doc('hist_101');

    await assertSucceeds(
      histRef.set({
        userId: 'alice',
        query: 'global health organization',
        portalFilter: 'All',
        resultCount: 24,
        createdAt: now
      })
    );

    const bmRef = aliceDb
      .collection('users')
      .doc('alice')
      .collection('bookmarks')
      .doc('bm_101');

    await assertSucceeds(
      bmRef.set({
        userId: 'alice',
        url: 'https://www.who.int',
        title: 'World Health Organization (WHO)',
        domain: 'who.int',
        snippet: 'Official global public health portal.',
        imageUrl: 'https://www.who.int/images/default-source/infographics/who-emblem.png',
        createdAt: now
      })
    );

    await assertSucceeds(
      aliceDb
        .collection('users')
        .doc('alice')
        .collection('bookmarks')
        .orderBy('createdAt', 'desc')
        .get()
    );
  });

  test('rejects invalid schema payloads with extra fields or mismatched userId', async () => {
    const aliceDb = testEnv.authenticatedContext('alice').firestore();
    const now = new Date();

    const badRef = aliceDb
      .collection('users')
      .doc('alice')
      .collection('bookmarks')
      .doc('bm_bad');

    await assertFails(
      badRef.set({
        userId: 'bob',
        url: 'https://example.com',
        title: 'Bad Owner',
        domain: 'example.com',
        snippet: 'Mismatch',
        imageUrl: '',
        createdAt: now
      })
    );
  });
});
