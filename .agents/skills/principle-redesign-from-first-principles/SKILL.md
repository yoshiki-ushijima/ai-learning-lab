---
name: principle-redesign-from-first-principles
description: "既存の設計に新しい要件を組み込むときに適用する。"
disable-model-invocation: true
---

# 第一原理から再設計する

変更を既存の設計に継ぎ足さない。新しい要件が最初から基礎的な前提だったとしたらどう設計するか、改めて設計する。

- 影響を受けるファイルをすべて読み、現在の設計を理解する
- 「if we were writing this from scratch with this new requirement, what would we build?」と問う
- 変更をすべての参照箇所に反映する。型、ドキュメント、例、根拠のセクションなど。
- 再設計全体を考えたうえで、段階的に届ける

これは、既存設計に変更を統合するときに選択肢を保つための手法である。
