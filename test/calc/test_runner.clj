(ns calc.test-runner
  (:require [clojure.test :as test]
            [calc.core.calculator-test]))

(defn -main [& _]
  (let [result (test/run-tests 'calc.core.calculator-test)]
    (when (pos? (+ (:fail result) (:error result)))
      (System/exit 1))))
