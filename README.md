# 飲食店の会計を Lean 4 と Kotlin で照合する

同じ税抜1,500円のカレーを店内で食べるときと、持ち帰るときで、支払額はいくら変わるでしょうか。Lean 4 で会計ルールを定義し、そこから生成した4,051件の期待値を使って、Quarkus の `PaymentService` を Kotest で検査します。

## 会計ルール

1回の会計は店内飲食か持ち帰りのどちらかです。税抜合計（0〜1億円）、飲食区分、会計日、店舗のクーポン残高（0〜315,000円）を入力します。

| 飲食区分 | 通常の税率 | 2027年4月1日〜2029年3月31日の税率 | 期間中の割引 |
| --- | ---: | ---: | --- |
| 店内飲食（`DINE_IN`） | 10% | 10% | 税込額の7%、105円、店舗残高のうち最小額 |
| 持ち帰り（`TAKEOUT`） | 8% | 1% | なし |

税額と割引額はそれぞれ円未満を切り捨てます。期間外は割引なしです。[外食支援策の報道](https://diamond-rm.net/flash_news/567020/)を参考に、クーポンの対象、期間、計算方法はサンプル用に設定しました。

### 2027年4月1日に税抜1,500円のカレーを注文した場合

| 飲食区分 | 会計前の残高 | 税額 | 割引額 | 支払額 | 会計後の残高 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 店内飲食 | 315,000円 | 150円 | 105円 | 1,545円 | 314,895円 |
| 店内飲食 | 50円 | 150円 | 50円 | 1,600円 | 0円 |
| 持ち帰り | 315,000円 | 15円 | 0円 | 1,515円 | 315,000円 |

## 実行方法

JDK 21 と [elan](https://github.com/leanprover/elan) を用意し、リポジトリのルートで実行します。初回は依存関係のダウンロードが必要です。[lean-toolchain](lean/lean-toolchain) で Lean 4.14.0 を指定しています。Mathlib は不要です。

```sh
./gradlew --no-daemon clean check
```

Windows では `gradlew.bat --no-daemon clean check` を使います。IDE からは Gradle の `test` タスクを実行してください。

## 検証内容

1. `generateExpected` が [Payment.lean](lean/Payment.lean) の定義と証明をチェックし、`build/lean/payments.csv` を生成します。CSV だけを作る場合は `./gradlew generateExpected` を実行します。
2. [PaymentComparisonTest](src/test/kotlin/example/PaymentComparisonTest.kt) が [PaymentService](src/main/kotlin/example/PaymentService.kt) の返す税抜価格、税率、税額、割引額、支払額、残高を CSV と照合します。テストレポートは `build/reports/tests/test/index.html` に出力されます。

- **境界値の1,050件**で、期間の初日とその前日、最終日とその翌日、閏日の5日 × 飲食区分2通り × 価格15通り × 残高7通りを検査します。
- **連続会計の3,001件**では、Lean と Kotlin がそれぞれ前回の計算で得た残高を引き継ぎます。2027年4月に毎日100件、税抜1,500円の店内飲食に105円ずつ割引を適用すると、4月30日の最終会計で315,000円を使い切ります。5月1日の最初の会計は割引が0円になります。

Lean の `coupon_bounds` は割引額が残高と105円の両方を超えないことを、`conservation` は会計後の残高と割引額の和が会計前の残高に等しいことを証明します。Kotlin との一致を検査する範囲は上記の4,051件です。テストでは `PaymentService` を直接生成し、Quarkus の起動や DB の同時更新は扱いません。

## 会計フロー

以下は仕様を説明するための手書きの Mermaid 図です。

```mermaid
flowchart TD
    A{飲食区分} -->|店内飲食| B[消費税 10%]
    A -->|持ち帰り| C{減税期間内か}
    C -->|はい| D[消費税 1%]
    C -->|いいえ| E[消費税 8%]
    B --> F{クーポン適用期間内か}
    F -->|はい| G[税込額の7%・105円・残高の最小値を割引]
    F -->|いいえ| H[割引なし]
    D --> H
    E --> H
    G --> I[支払額と残高を計算]
    H --> I
```

## Lean の定義と証明から Kotest まで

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
