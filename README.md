# 飲食店の会計を Lean 4 と Kotest で照合する

JDK 21 と [elan](https://github.com/leanprover/elan) を用意し、このディレクトリで実行します。初回は依存関係のダウンロードが必要です。Lean は lean/lean-toolchain に従って 4.14.0 を使います。Mathlib は不要です。

```sh
./gradlew clean check
```

Windows では gradlew.bat clean check を使います。IDE では Gradle の test タスクを実行してください。

1. generateExpected が lean/Payment.lean の証明を検査し、実行して build/lean/payments.csv を毎回生成します。生成失敗時はビルドが停止します。
2. PaymentComparisonTest が CSV の入力で PaymentService.calculate を呼び、価格、税率、税額、割引額、支払額、残高を一括比較します。失敗した行は build/reports/tests/test/index.html で確認できます。
3. 境界日と閏日の5日 × 2区分 × 15価格 × 7残高を検査します。続いて2027年4月に1日100件、各1,500円の店内会計を行い、5月1日にさらに1件処理します。Lean と Kotlin はそれぞれ自身の計算した残高を次の会計に渡します。

期待値のみを確認するには ./gradlew generateExpected を実行します。ケース数を変更する際は Kotest の件数チェックも更新してください。

## モデルの前提

[東海テレビの記事](https://news.yahoo.co.jp/articles/6f2e044460fe1bd5672c7e38c3bb9597c5db370c) を題材にした試算です。検討段階のクーポンについては、次の仮定を置きました。

- 店内10%、持ち帰り8%。2027年4月1日から2029年3月31日まで持ち帰り1%。
- 同期間の店内飲食のみ税込額の7%を割引。1会計105円と店舗残高の小さい方が上限。税と割引はそれぞれ円未満切り捨て。
- 税抜0〜1億円、補助残高0〜315,000円。発行経費は対象外。

Lean の定理は割引の上限と残高の保存を自然数について示します。比較テストの対象は生成した有限の入力です。Quarkus Arc の CDI Bean を直接生成する単体テストで、Quarkus の起動、DB、同時決済は対象外です。

## 会計フロー

以下は仕様を説明するための手書きの Mermaid 図です。

```mermaid
flowchart TD
    A{飲食区分} -->|店内| B[消費税 10%]
    A -->|持ち帰り| C{減税期間内か}
    C -->|はい| D[消費税 1%]
    C -->|いいえ| E[消費税 8%]
    B --> F{減税期間内か}
    F -->|はい| G[税込額の7%・105円・残高の最小値を割引]
    F -->|いいえ| H[割引なし]
    D --> H
    E --> H
    G --> I[支払額と残高を計算]
    H --> I
```

## Lean の定義と証明の依存関係

矢印は参照される定義や定理から、それを使う定義や定理へ向かいます。

```mermaid
flowchart LR
    active --> taxRate
    active --> coupon
    DiningType --> taxRate
    DiningType --> coupon
    taxRate --> calculate
    coupon --> calculate
    coupon --> coupon_bounds
    coupon_bounds --> conservation
    calculate --> emit
    emit --> main
    main --> CSV[期待値 CSV]
    CSV --> PaymentComparisonTest
    PaymentService --> PaymentComparisonTest
```
