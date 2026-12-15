import Std

inductive DiningType where
  | dineIn | takeout
  deriving DecidableEq

-- 日付は YYYYMMDD の整数として比較する。
def active (date : Nat) : Bool :=
  decide (20270401 ≤ date ∧ date ≤ 20290331)

def taxRate (kind : DiningType) (date : Nat) : Nat :=
  match kind with
  | .dineIn => 10
  | .takeout => if active date then 1 else 8

def coupon (gross budget : Nat) (kind : DiningType) (date : Nat) : Nat :=
  if kind = .dineIn ∧ active date = true then
    min budget (min 105 (gross * 7 / 100))
  else 0

theorem coupon_bounds (g b : Nat) (k : DiningType) (d : Nat) :
    coupon g b k d ≤ b ∧ coupon g b k d ≤ 105 := by
  unfold coupon
  split <;> omega

theorem conservation (g b : Nat) (k : DiningType) (d : Nat) :
    b - coupon g b k d + coupon g b k d = b :=
  Nat.sub_add_cancel (coupon_bounds g b k d).1

structure Result where
  rate : Nat
  tax : Nat
  discount : Nat
  total : Nat
  remaining : Nat

def calculate (p b : Nat) (k : DiningType) (d : Nat) : Result :=
  let rate := taxRate k d
  let tax := p * rate / 100
  let gross := p + tax
  let discount := coupon gross b k d
  ⟨rate, tax, discount, gross - discount, b - discount⟩

example : (calculate 1500 315000 .dineIn 20270401).total = 1545 := by decide
example : (calculate 1500 315000 .takeout 20270401).total = 1515 := by decide

def emit (out : IO.FS.Handle) (suite : String) (p b : Nat)
    (k : DiningType) (d : Nat) : IO Nat := do
  let r := calculate p b k d
  let kind := if k = .dineIn then "DINE_IN" else "TAKEOUT"
  out.putStrLn s!"{suite},{p},{kind},{d},{b},{r.rate},{r.tax},{r.discount},{r.total},{r.remaining}"
  return r.remaining

def main (args : List String) : IO Unit := do
  let [path] := args | throw (IO.userError "Expected output path")
  IO.FS.withFile path .write fun out => do
    out.putStrLn "suite,price,type,date,budget,rate,tax,coupon,total,remaining"
    for d in [20270331, 20270401, 20280229, 20290331, 20290401] do
      for k in [DiningType.dineIn, .takeout] do
        for p in [0, 1, 9, 10, 13, 14, 99, 100, 1000, 1363, 1364, 1500, 5000, 10000, 100000000] do
          for b in [0, 1, 50, 104, 105, 106, 315000] do
            let _ ← emit out "matrix" p b k d
    let mut balance := 315000
    for i in [:3001] do
      balance ← emit out "sequence" 1500 balance .dineIn (if i == 3000 then 20270501 else 20270401 + i / 100)
