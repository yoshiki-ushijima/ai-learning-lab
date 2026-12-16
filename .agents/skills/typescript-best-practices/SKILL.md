---
name: typescript-best-practices
description: TypeScriptのベストプラクティス。.ts または .tsx ファイルを読む、または編集する際に使う。
paths: ["**/*.ts", "**/*.tsx"]
disable-model-invocation: true
---

# TypeScript best practices

**type-system-discipline** 原則スキルを最初に適用する。

| Rule | Summary |
|------|---------|
| Discriminated unions | `kind` のリテラル判別子でバリアントをモデル化し、表現不可能な状態を作る。任意フィールドの寄せ集めは使わない。 |
| Branded types | プリミティブ型に `& { readonly __brand: "X" }` を付け、混同を防ぐ。境界で一度だけ検証する。ブランドは、`input is AgentId` のような検証する型ガードから生じるもので、`as` から作らない。 |
| Constructive modeling | 不正な値を構築できない形にする。空でない値には `[T, ...T[]]`、偶数個の値には `[T, T][]`、範囲には `start` と `duration` を使う。実行時ガードでも、洗練型を望むだけの設計でもない。 |
| Simplest total type | 配列に対するすべての操作が全域的である間は `T[]` のままにする。緩い型のために `NonEmpty<T>` に強めるのは、`!`、キャスト、「起きないはず」という例外が必要になる場合に限る。 |
| `unknown` over `any` | 外部データには `unknown` を使う。 |
| Schemas before guards | プロパティごとの型ガードを手書きする前に、リポジトリの実行時スキーマライブラリを使い、`z.infer` などで型を推論する。 |
| No `as` casts | すべての `as` は実行時クラッシュにつながりうる。検証後に限りキャストする。 |
| Narrowing hierarchy | 判別子によるswitch > `in` 演算子 > `typeof`/`instanceof` > ユーザー定義型ガード > `as`。 |
| Type guards | 型ガードは主張を検証しなければならない。嘘をつく型ガードは、安全だと示す名前の裏にバグを隠すため、`as` より悪い。`isX` または `hasX` と命名する。 |
| Exhaustiveness | default節に `const _exhaustive: never = x;` をインラインで置き、新しいバリアントが加わった場合にコンパイラーエラーを発生させる。 |
| `satisfies` over `as` | リテラル型を広げずに値を検証する。 |
| Boundary validation | データが入る境界で、名前付きドメイン型にパースする。`Record<string, unknown>`（表記が異なる場合も含む）はそのパース箇所で止める。内部では型を信頼する。**boundary-discipline** 原則スキルを参照。 |
| Schema-derived types | 新しいインターフェースを宣言する前に、`Pick`/`Omit`/`Parameters`/`ReturnType`/`Awaited`/`typeof` を検討する。 |
| Object args | 位置引数ではなくオブジェクトを渡し、引数の順序を見て分かるようにする。ホットパス（フレームごとの描画、tokenizer、parser）では省略する。 |
| Real tests | 実行できるものをモックしない。リークや破棄可能性のチェックを含む、フレームワークの実際のテスト機能を優先し、実行中のビルドでUIを検証する。ローカルで実行できないものだけをモックする。 |
| Structured telemetry | IDからデバッグできるだけのコンテキストを含む、構造化ロガーの診断情報を優先する。出荷コードで `console.log` を使わない。 |

例: `references/patterns.md`。
