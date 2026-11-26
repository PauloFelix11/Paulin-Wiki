// IndexedDB mínimo: um banco com dois "armários": `kv` (dados) e `images` (fotos como Blob).
const DB_NAME = 'paulinwiki'
const DB_VERSION = 1

let dbPromise: Promise<IDBDatabase> | null = null

function open(): Promise<IDBDatabase> {
  if (!dbPromise) {
    dbPromise = new Promise((resolve, reject) => {
      const req = indexedDB.open(DB_NAME, DB_VERSION)
      req.onupgradeneeded = () => {
        const db = req.result
        if (!db.objectStoreNames.contains('kv')) db.createObjectStore('kv')
        if (!db.objectStoreNames.contains('images')) db.createObjectStore('images')
      }
      req.onsuccess = () => resolve(req.result)
      req.onerror = () => reject(req.error)
    })
  }
  return dbPromise
}

function tx<T>(store: 'kv' | 'images', mode: IDBTransactionMode, run: (s: IDBObjectStore) => IDBRequest<T> | void): Promise<T> {
  return open().then(
    (db) =>
      new Promise<T>((resolve, reject) => {
        const t = db.transaction(store, mode)
        const req = run(t.objectStore(store))
        t.oncomplete = () => resolve(req ? (req.result as T) : (undefined as T))
        t.onerror = () => reject(t.error)
        t.onabort = () => reject(t.error)
      }),
  )
}

export const kv = {
  get: <T>(key: string) => tx<T | undefined>('kv', 'readonly', (s) => s.get(key) as IDBRequest<T | undefined>),
  set: (key: string, value: unknown) => tx<void>('kv', 'readwrite', (s) => { s.put(value, key) }),
}

export const imageStore = {
  get: (path: string) => tx<Blob | undefined>('images', 'readonly', (s) => s.get(path) as IDBRequest<Blob | undefined>),
  put: (path: string, blob: Blob) => tx<void>('images', 'readwrite', (s) => { s.put(blob, path) }),
  delete: (path: string) => tx<void>('images', 'readwrite', (s) => { s.delete(path) }),
  keys: () => tx<IDBValidKey[]>('images', 'readonly', (s) => s.getAllKeys()).then((k) => k.map(String)),
}

/** Só para testes: começa do zero. */
export async function resetForTests() {
  if (dbPromise) (await dbPromise).close()
  dbPromise = null
  await new Promise<void>((resolve) => {
    const r = indexedDB.deleteDatabase(DB_NAME)
    r.onsuccess = r.onerror = r.onblocked = () => resolve()
  })
}
