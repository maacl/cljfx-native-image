(ns calc.core.calculator
  "Pure calculator state transitions, independent of JavaFX."
  (:require [clojure.string :as str])
  (:import [java.math BigDecimal MathContext]))

(def initial-state
  {:display "0"
   :accumulator nil
   :operator nil
   :replace-display? true
   :awaiting-operand? false
   :repeat-operation nil
   :error? false})

(defn- number-value [text]
  (BigDecimal. ^String text))

(defn- format-number [^BigDecimal value]
  (let [normalized (.stripTrailingZeros value)]
    (if (zero? (.compareTo normalized BigDecimal/ZERO))
      "0"
      (.toPlainString normalized))))

(defn- calculate [operator ^BigDecimal left ^BigDecimal right]
  (case operator
    :add (.add left right)
    :subtract (.subtract left right)
    :multiply (.multiply left right)
    :divide (when-not (zero? (.compareTo right BigDecimal/ZERO))
              (.divide left right MathContext/DECIMAL128))))

(defn- error-state []
  (assoc initial-state :display "Cannot divide by zero" :error? true))

(defn- digit [state value]
  (let [state (if (:error? state) initial-state state)
        display (:display state)
        next-display (cond
                       (:replace-display? state) value
                       (contains? #{"0" "-0"} display)
                       (if (= display "-0") (str "-" value) value)
                       :else (str display value))]
    (assoc state
           :display next-display
           :replace-display? false
           :awaiting-operand? false
           :repeat-operation nil
           :error? false)))

(defn- decimal-point [state]
  (let [state (if (:error? state) initial-state state)
        display (:display state)]
    (if (str/includes? display ".")
      state
      (assoc state
             :display (if (:replace-display? state)
                        "0."
                        (str display "."))
             :replace-display? false
             :awaiting-operand? false
             :repeat-operation nil
             :error? false))))

(defn- sign [state]
  (if (:error? state)
    state
    (if (and (:replace-display? state) (:operator state))
      (assoc state
             :display "-0"
             :replace-display? false
             :awaiting-operand? false
             :repeat-operation nil)
      (let [display (:display state)
            next-display (cond
                           (contains? #{"0" "-0"} display) "0"
                           (str/starts-with? display "-") (subs display 1)
                           :else (str "-" display))]
        (assoc state
               :display next-display
               :replace-display? false
               :awaiting-operand? false
               :repeat-operation nil)))))

(defn- choose-operator [state operator]
  (if (:error? state)
    state
    (let [current (number-value (:display state))]
      (if (and (:operator state) (not (:replace-display? state)))
        (if-let [result (calculate (:operator state) (:accumulator state) current)]
          (assoc state
                 :display (format-number result)
                 :accumulator result
                 :operator operator
                 :replace-display? true
                 :awaiting-operand? true
                 :repeat-operation nil)
          (error-state))
        (assoc state
               :accumulator (or (:accumulator state) current)
               :operator operator
               :replace-display? true
               :awaiting-operand? true
               :repeat-operation nil)))))

(defn- equals [state]
  (cond
    (:error? state) state
    (:operator state)
    (let [right (if (:awaiting-operand? state)
                  (:accumulator state)
                  (number-value (:display state)))
          operator (:operator state)
          left (:accumulator state)]
      (if-let [result (calculate operator left right)]
        (assoc state
               :display (format-number result)
               :accumulator nil
               :operator nil
               :replace-display? true
               :awaiting-operand? false
               :repeat-operation [operator right])
        (error-state)))
    (:repeat-operation state)
    (let [[operator right] (:repeat-operation state)
          left (number-value (:display state))]
      (if-let [result (calculate operator left right)]
        (assoc state
               :display (format-number result)
               :replace-display? true
               :awaiting-operand? false)
        (error-state)))
    :else state))

(defn- percent [state]
  (if (:error? state)
    state
    (let [^BigDecimal current (number-value (:display state))
          value (if (and (:operator state)
                         (contains? #{:add :subtract} (:operator state)))
                  (.divide (.multiply ^BigDecimal (:accumulator state) current)
                           (BigDecimal. "100")
                           MathContext/DECIMAL128)
                  (.divide current (BigDecimal. "100") MathContext/DECIMAL128))]
      (assoc state
             :display (format-number value)
             :replace-display? true
             :awaiting-operand? false
             :repeat-operation nil))))

(defn- clear-entry [state]
  (assoc state
         :display "0"
         :replace-display? true
         :awaiting-operand? false
         :repeat-operation nil
         :error? false))

(defn- backspace [state]
  (if (or (:error? state) (:awaiting-operand? state))
    state
    (let [display (:display state)
          shortened (subs display 0 (dec (count display)))
          next-display (if (or (empty? shortened) (= shortened "-") (= shortened "-0"))
                         "0"
                         shortened)]
      (assoc state
             :display next-display
             :replace-display? false
             :repeat-operation nil))))

(defn press
  "Apply a calculator key to a state and return the next state.

  Keys are digit keywords such as :digit-7, or one of :decimal, :sign,
  :percent, :backspace, :clear-entry, :clear, :add, :subtract, :multiply,
  :divide, and :equals."
  [state key]
  (cond
    (= key :clear) initial-state
    (and (keyword? key) (re-matches #"digit-[0-9]" (name key)))
    (digit state (subs (name key) 6))
    (= key :decimal) (decimal-point state)
    (= key :sign) (sign state)
    (= key :percent) (percent state)
    (= key :backspace) (backspace state)
    (= key :clear-entry) (clear-entry state)
    (contains? #{:add :subtract :multiply :divide} key) (choose-operator state key)
    (= key :equals) (equals state)
    :else (throw (ex-info "Unknown calculator key" {:key key}))))
