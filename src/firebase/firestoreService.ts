import { SearchDocument, CrawlQueueItem } from "../types/search";

export const FIRESTORE_DATABASE_ID =
  "ai-studio-android-privasea-7544e5d7-4096-48fe-9a3d-0726db774515";

export interface PivaFirestoreStore {
  getSearchDocuments(userId: string): Promise<SearchDocument[]>;
  upsertSearchDocument(doc: SearchDocument): Promise<boolean>;
  getCrawlQueue(userId: string): Promise<CrawlQueueItem[]>;
  upsertCrawlQueueItem(item: CrawlQueueItem): Promise<void>;
}
