---
name: unslop
description: 文章からAIらしい癖を取り除く。
disable-model-invocation: true
---

# Unslop

文章を編集してAIらしいパターンを取り除く。以下のパターンを確認してから書き直す。意味を保ち、意図されたトーンに合わせる。

ルール番号は固定IDであり、他のスキルが参照する。ルールを削除しても番号は欠番のままにする。

<!-- markdownlint-disable MD029 -->

3. 事実を加えない、末尾の「-ing」句を使わない（"highlighting..."、"ensuring..."）。
5. 曖昧な帰属表現（"experts believe"）を使わない。情報源を示すか、削除する。
7. AI語彙を使わない: additionally、crucial、delve、enhance、foster、landscape、pivotal、showcase、testament、underscore、vibrant。
8. "serves as"、"stands as"、"boasts"、"features" ではなく、"is" または "has" と言う。
9. "not just X, but Y" を使わない。要点を述べる。
10. どんな考えも無理に3つ組にしない。
11. 物事の呼び名を1つにする。同じ名前を繰り返し使う。
12. XとYが実際の尺度の両端にある場合を除き、"from X to Y" を使わない。
13. em dash、en dash、ダッシュ代わりのハイフンを使わず、代わりに括弧も使わない。ピリオドかカンマを使う。
14. コロンはリストまたは例の前にのみ置き、文中の接続には使わない。
15. すべての固有名詞や頭字語を太字にしない。
16. 行の内容を言い直すだけの「太字のラベルとコロン」を使わない（"**Performance:** Performance improved..."）。新しい詳細を加える太字の導入句をピリオドで終える形ならよい。
17. 見出しは文頭のみ大文字にする。
18. 装飾目的の絵文字を使わない。
19. ストレートクォートを使う。
20. チャットボットの決まり文句（"I hope this helps!"、"Let me know if..."）を使わない。
22. 褒めたり同意したりする前置きをしない。すぐ本題に答える。
23. 冗長な表現を削る。"In order to" は "to" にする。"it is important to note that" は削除する。
24. 留保表現は1つまで: "may"。
25. 汎用的な結論を使わない。具体的な計画や事実を述べる。
26. 抽象的な比喩名詞を使わない: substrate、wedge、vector、nexus、primitive、harness、surface、scaffolding、paradigm、ratchet、north star、flywheel。具体的な語を使う。
27. どう感じるかではなく、何をするかを述べる。仕組みや数値を示す。別のプロジェクトの文書にもそのまま使える文は削る。
28. 1文に1つの考えを入れる。読み返さないと理解できない文は分割する。
29. 能動態を使う。行為者が不明、または重要でない場合を除き、行為者を明示する。
30. 副詞を削るか、より強い動詞を使う。数値を示す。
31. 平易な語を使う。"utilize" や "leverage" ではなく "use" と言う。
32. 文字どおりの表現が使えるなら、比喩、格言、コードを擬人化する表現、比喩的な動詞を使わない。
33. 冠詞と動詞を備えた完全な文を書く。矢印や略語は言葉で書き表す。

<!-- markdownlint-enable MD029 -->
