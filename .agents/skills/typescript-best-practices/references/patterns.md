# TypeScriptパターン

`SKILL.md` の各ルールに対応するコード例を示す。基礎となる原則は言語に依存しない。**type-system-discipline** と **boundary-discipline** 原則スキルを参照。

## ブランド型

プリミティブ型にブランドを付け、混同を防ぐ。境界で一度だけ検証する。後続のコードでは型を信頼する。

```ts
type AgentId = string & { readonly __brand: "AgentId" };

function isAgentId(input: string): input is AgentId {
  return isUUID(input);
}

function parseAgentId(input: string): AgentId {
  if (!isAgentId(input)) throw new Error(`Invalid agent id: ${input}`);
  return input;
}

function focusAgent(id: AgentId): void {
  /* input is trusted */
}
```

`readonly __brand: 'X'` の形式に合わせる。新しい規約を作らない。

## 判別可能なユニオン

バリアントをリテラル判別子でモデル化する。すべてのバリアントでフィールド名を共通にし、各値を一意にすることで、ありえない組み合わせを表現できなくする。

```ts
// Don't. Boolean + optionals lets contradictory states exist.
type DiffState = { loading: boolean; diff?: GitDiff; error?: string };

// Do. Only valid states exist.
type DiffState =
  | { kind: "loading" }
  | { kind: "ready"; diff: GitDiff }
  | { kind: "error"; error: string };
```

判別子の名前（`kind`、`type`、`tag`）を1つ選び、一貫して使う。

## 構成的なモデリング

緩い型を実行時チェックで制限するのではなく、すべてが有効な要素から型を構成する。

可変長タプルによる空でない値:

```ts
type NonEmpty<T> = [T, ...T[]];

// Don't: T[] plus a length check every caller must repeat
function pickWinner(entries: string[]): string {
  if (entries.length === 0) throw new Error("no entries");
  return entries[Math.floor(Math.random() * entries.length)];
}

// Do: an empty value of the type can't exist
function pickWinner(entries: NonEmpty<string>): string {
  return entries[Math.floor(Math.random() * entries.length)];
}
```

通常の `T[]` が渡される場合は、ガードで一度だけ絞り込む。その事実は型を通じて伝わる:

```ts
const isNonEmpty = <T>(arr: T[]): arr is NonEmpty<T> => arr.length > 0;
```

偶数個の要素をペアで表す:

```ts
type Pairs<T> = [T, T][];
```

開始時刻と期間で時間範囲を表す:

```ts
// Don't: a comment holds the invariant
type TimeRange = { start: Date; end: Date }; // start <= end

// Do: a negative range can't be written; derive end when needed
type TimeRange = { start: Date; durationMs: number };
```

`durationMs` は通常の数値のままにする。反射的にブランドを付けず、期間が必要な箇所に生の数値を渡せてしまう場合に限り、ブランド型（「ブランド型」を参照）にする。不正な状態を構築できない表現を選び、その上に必要な読み取り方法（`pairs.flat()`、`rangeEnd()` ヘルパーなど）を公開する。

## 最も単純な全域型

すべての型を強めない。すべての操作が全域的である場合は `T[]` のままにする:

```ts
const sum = (xs: number[]) => xs.reduce((a, b) => a + b, 0); // [] is 0, fine
```

緩い型のために使用箇所で嘘をつく必要がある場合は、型を強める。兆候は `!`、`arr[0] as T`、「起きるはずがない」という例外である:

```ts
// Don't: partiality smuggled past the compiler
function newestSession(sessions: Session[]): Session {
  return sessions.at(0)!;
}

// Do: strengthen the input; the assertion disappears
function newestSession(sessions: NonEmpty<Session>): Session {
  return sessions[0];
}
```

結果を `Session | undefined` に弱める方法も、もう1つの全域的なシグネチャである。

## `unknown` を `any` より優先

外部データは常に `unknown` とする。使う前に型を絞り込む。

```ts
// Don't
function handle(input: any) {
  return input.foo.bar;
}

// Do
function handle(input: unknown) {
  if (typeof input === "object" && input !== null && "foo" in input) {
    // narrowed; compiler verifies access
  }
}
```

外部ソースには、RPCペイロード、`JSON.parse`、`postMessage`、IPC、ファイルの内容、環境変数、データベースの結果がある。

## 手書きガードより先にスキーマを使う

外部データに対するプロパティごとの型ガードを書く前に、リポジトリの実行時スキーマライブラリと既存スキーマを確認する。1つのスキーマに検証を担わせ、そこからTypeScriptの型を導出する。相互にずれていく可能性のあるスキーマ、重複インターフェース、ガードを個別に保守しない。

```ts
import { z } from "zod";

const UserSchema = z.object({
  id: z.string().uuid(),
  role: z.enum(["admin", "member"]),
});

type User = z.infer<typeof UserSchema>;

function parseUser(input: unknown): User {
  return UserSchema.parse(input);
}
```

失敗が想定される分岐である場合は `safeParse` を使う。別のスキーマライブラリを使うリポジトリでは、同等の型推論ヘルパーを使う。1つのガードのために新しいスキーマ依存関係を追加しない。このルールでは、コードベースがすでに信頼しているスキーマシステムを優先する。

## `as` キャストを使わない

すべての `as` は実行時クラッシュにつながる可能性がある。型システムが主張を検証した後に限りキャストする。

```ts
import { z } from "zod";

// Don't
const user = data as User;

// Don't
function isUser(data: unknown): data is User {
  return typeof data === "object" && data !== null && "id" in data;
}

// Do
const userSchema = z.object({ id: z.string(), name: z.string() });
type User = z.infer<typeof userSchema>;

function parseUser(data: unknown): User {
  return userSchema.parse(data);
}
```

型を先に定義した場合は、検証関数が証明する型を注釈する。コンパイラーは、その型より不十分な検証関数を拒否する。以下のオブジェクトから `name` を削除すると、代入がコンパイルに失敗する。

```ts
type User = { id: string; name: string };

const userSchema: z.ZodType<User> = z.object({ id: z.string(), name: z.string() });
```

既存コードから `as` を取り除くリファクタリングでは、TypeScriptが推論できない理由を特定する:

- 判別子がない: 判別子を追加し、判別可能なユニオンに切り替える。
- 元の型が広すぎる（例: `Record<string, unknown>`）: 型を絞り込む。
- 型のない境界: データの形を管理するスキーマでパースする。スキーマがない場合に限り追加する。
- 実際に型で表現できない: ブランド型または `satisfies` を使う。

## 型の絞り込みの優先順位

優先度の高い順に示す:

1. **判別可能なユニオンのswitch / if。** コンパイラーが自動的に型を絞り込む。
2. **`in` 演算子。** `"key" in obj` によって、そのキーを含むバリアントに絞り込まれる。
3. **`typeof` / `instanceof`。** プリミティブ型とクラスのインスタンスに使う。
4. **ユーザー定義型ガード。** 上記で不十分な場合に使う。
5. **`as` キャスト。** 検証後に限り使う。

```ts
function area(s: Shape): number {
  if ("radius" in s) return Math.PI * s.radius ** 2; // narrowed to circle
  return s.width * s.height; // narrowed to rect
}
```

## 型ガード

ガードは主張を実際に検証しなければならない。嘘をつくガードは `as` より悪い。

```ts
function isCircle(s: Shape): s is Shape & { kind: "circle" } {
  return s.kind === "circle";
}
```

可能であれば判別子による絞り込みを優先する。

## 網羅性

default節で、判別子を `never` 型のローカル変数に代入する。

```ts
// Value-returning switch
function area(s: Shape): number {
  switch (s.kind) {
    case "circle":
      return Math.PI * s.radius ** 2;
    case "rect":
      return s.width * s.height;
    default: {
      const _exhaustive: never = s;
      return _exhaustive;
    }
  }
}

// Void switch
function handle(s: Shape): void {
  switch (s.kind) {
    case "circle":
      drawCircle(s);
      break;
    case "rect":
      drawRect(s);
      break;
    default: {
      const _exhaustive: never = s;
      void _exhaustive;
    }
  }
}
```

値を返すswitchではreturn形式を、文として使うswitchではvoid形式を使う。

## `satisfies` を `as` より優先

`satisfies` はリテラル型を広げずに検証する。

```ts
// Don't. Widens, loses literal types.
const config = { theme: "dark", cols: 3 } as Config;

// Do. Validates AND preserves literal types.
const config = { theme: "dark", cols: 3 } satisfies Config;
// config.theme is "dark" (literal), not string
```

## 境界での検証

データが入る境界で一度だけ検証する。内部では型を信頼する。**boundary-discipline** 原則スキルを参照。

- **ワイヤ形式**（proto、JSON-RPC）: 前方互換の変更で古いクライアントが壊れないよう、`ignoreUnknownFields` を指定してパースする。
- **永続化されたJSON:** バージョン付きblobを使い、パースをtry/catchで囲む。
- **呼び出しチェーンの奥で再検証しない。**

## スキーマから導出する型

`.proto`、OpenAPI仕様、GraphQLスキーマ、データベースマイグレーションがすでに形を定義している場合は、重複して定義せず、生成された型から導出する。

```ts
// Don't. Duplicate shape, drifts when the schema changes.
type CheckSummary = {
  totalCount: number;
  checks: { name: string; status: string }[];
};
function renderChecks(s: CheckSummary) {
  /* ... */
}

// Do. Derive from the generated schema type.
import type { ChecksMessage } from "<generated module>";
function renderChecks(s: Pick<ChecksMessage, "totalCount" | "checks">) {
  /* ... */
}
```

新しいインターフェースを書く前に、`Pick`、`Omit`、`Parameters`、`ReturnType`、`Awaited`、`typeof` の利用を検討する。

## オブジェクト引数

```ts
// Don't. Swap two args, still compiles.
openFile(uri, {
  startLineNumber: 10,
  startColumn: 1,
  endLineNumber: 10,
  endColumn: 1,
});

// Do. Order-independent, self-documenting.
openFile({
  uri,
  selection: {
    startLineNumber: 10,
    startColumn: 1,
    endLineNumber: 10,
    endColumn: 1,
  },
});
```

ホットパスでは省略する。フレームごとの描画、tokenizer、parserなど、割り当てコストが重要なタイトなループが該当する。
