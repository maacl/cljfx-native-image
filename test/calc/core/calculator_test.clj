(ns calc.core.calculator-test
  (:require [clojure.test :refer [deftest is testing]]
            [calc.core.calculator :as calculator]))

(defn press-all [keys]
  (reduce calculator/press calculator/initial-state keys))

(defn display-after [keys]
  (:display (press-all keys)))

(deftest digit-and-decimal-entry
  (testing "digits replace the initial zero and subsequent digits append"
    (is (= "407" (display-after [:digit-4 :digit-0 :digit-7])))
    (is (= "0" (display-after [:digit-0 :digit-0])))
    (is (= "0.05" (display-after [:decimal :digit-0 :digit-5]))))
  (testing "decimal point is accepted at most once"
    (is (= "12.3" (display-after [:digit-1 :digit-2 :decimal :decimal :digit-3]))))
  (testing "signed operands can be entered after an operator"
    (is (= "2" (display-after [:digit-5 :add :sign :digit-3 :equals])))
    (is (= "-0.5" (display-after [:digit-0 :decimal :digit-5 :sign])))))

(deftest arithmetic
  (doseq [[label keys expected]
          [["addition" [:digit-1 :digit-2 :add :digit-3 :equals] "15"]
           ["subtraction" [:digit-9 :subtract :digit-4 :equals] "5"]
           ["multiplication" [:digit-6 :multiply :digit-7 :equals] "42"]
           ["division" [:digit-2 :digit-2 :divide :digit-7 :equals] "3.142857142857142857142857142857143"]
           ["exact decimal arithmetic" [:digit-0 :decimal :digit-1 :add
                                        :digit-0 :decimal :digit-2 :equals] "0.3"]
           ["chained operations run left to right"
            [:digit-2 :add :digit-3 :multiply :digit-4 :equals] "20"]
           ["equals repeats the last operation"
            [:digit-2 :add :digit-3 :equals :equals] "8"]
           ["equals after an operator repeats its left operand"
            [:digit-5 :multiply :equals] "25"]]]
    (testing label
      (is (= expected (display-after keys))))))

(deftest operator-entry-and-clearing
  (testing "choosing another operator replaces the pending operator"
    (is (= "5" (display-after [:digit-8 :add :subtract :digit-3 :equals]))))
  (testing "clear entry preserves a pending operation"
    (is (= "10" (display-after [:digit-8 :add :digit-4 :clear-entry
                                :digit-2 :equals]))))
  (testing "clear entry makes the current value zero"
    (is (= "2" (display-after [:digit-8 :clear-entry :add :digit-2 :equals]))))
  (testing "all clear resets the full state"
    (is (= calculator/initial-state
           (press-all [:digit-8 :add :digit-4 :clear]))))
  (testing "backspace edits the current entry and an empty entry becomes zero"
    (is (= "12." (display-after [:digit-1 :digit-2 :decimal :digit-3 :backspace])))
    (is (= "0" (display-after [:digit-1 :backspace])))))

(deftest backspace-edits-results
  (testing "a result can be edited and extended with new digits"
    (is (= "2" (display-after [:digit-2 :add :digit-2 :digit-3 :equals :backspace])))
    (is (= "29" (display-after [:digit-2 :add :digit-2 :digit-3 :equals
                                :backspace :digit-9]))))
  (testing "editing a result clears repeated equals and uses the edited value"
    (is (= "2" (display-after [:digit-2 :add :digit-2 :digit-3 :equals
                               :backspace :equals])))
    (is (= "5" (display-after [:digit-2 :add :digit-2 :digit-3 :equals
                               :backspace :add :digit-3 :equals]))))
  (testing "negative and decimal results can be edited"
    (is (= "-12" (display-after [:digit-0 :subtract :digit-1 :digit-2 :decimal
                                 :digit-5 :equals :backspace :backspace])))
    (is (= "0." (display-after [:digit-5 :digit-0 :percent :backspace]))))
  (testing "deleting a single-digit result leaves zero"
    (is (= "0" (display-after [:digit-2 :add :digit-3 :equals :backspace])))
    (is (= "6" (display-after [:digit-2 :add :digit-3 :equals
                               :backspace :digit-6]))))
  (testing "backspace does not change a pending operator or an error"
    (is (= "15" (display-after [:digit-1 :digit-2 :add :backspace
                                :digit-3 :equals])))
    (let [error (press-all [:digit-1 :divide :digit-0 :equals])]
      (is (= error (calculator/press error :backspace))))))

(deftest signs-and-percentages
  (testing "sign toggles nonzero values without producing negative zero"
    (is (= "-12" (display-after [:digit-1 :digit-2 :sign])))
    (is (= "0" (display-after [:digit-0 :sign]))))
  (testing "percent is a percentage of the left operand for addition/subtraction"
    (is (= "220" (display-after [:digit-2 :digit-0 :digit-0
                                 :add :digit-1 :digit-0 :percent :equals])))
    (is (= "180" (display-after [:digit-2 :digit-0 :digit-0
                                 :subtract :digit-1 :digit-0 :percent :equals]))))
  (testing "percent scales a standalone, multiplication, or division operand"
    (is (= "0.5" (display-after [:digit-5 :digit-0 :percent])))
    (is (= "20" (display-after [:digit-2 :digit-0 :digit-0 :multiply
                                :digit-1 :digit-0 :percent :equals])))
    (is (= "2000" (display-after [:digit-2 :digit-0 :digit-0 :divide
                                  :digit-1 :digit-0 :percent :equals])))))

(deftest invalid-operations-and-input
  (testing "division by zero enters an error state and a digit starts a new entry"
    (let [failed (press-all [:digit-9 :divide :digit-0 :equals])]
      (is (:error? failed))
      (is (= "Cannot divide by zero" (:display failed)))
      (is (= "7" (:display (calculator/press failed :digit-7))))
      (is (= calculator/initial-state (calculator/press failed :clear)))))
  (testing "all four operations handle negative operands"
    (is (= "-6" (display-after [:digit-2 :sign :multiply :digit-3 :equals])))
    (is (= "-2" (display-after [:digit-6 :sign :divide :digit-3 :equals]))))
  (testing "unknown keys are reported"
    (is (thrown-with-msg? clojure.lang.ExceptionInfo
                          #"Unknown calculator key"
                          (calculator/press calculator/initial-state :unknown)))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo
                          #"Unknown calculator key"
                          (calculator/press calculator/initial-state :digit-12)))))
