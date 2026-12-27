(ns launcher.calc
  "Native entry point. Initialized at build time: it only starts JavaFX and
  loads the app at run time."
  (:require [clojure.set]
            [clojure.string])
  (:import [javafx.application Application Platform]
           [javafx.scene Parent]
           [javafx.scene.control Button Label]
           [javafx.stage Window])
  (:gen-class))

(gen-class :name launcher.CalcApp
           :extends javafx.application.Application
           :prefix "app-")

(defn- on-fx-thread
  "Run `f` on the JavaFX thread and return its result."
  [f]
  (let [result (promise)]
    (Platform/runLater #(deliver result (try (f) (catch Throwable t t))))
    (let [value @result]
      (if (instance? Throwable value)
        (throw value)
        value))))

(defn- root ^Parent []
  (.getRoot (.getScene ^Window (first (Window/getWindows)))))

(defn- click-key [key]
  (on-fx-thread #(let [^Button button (.lookup (root) (str "#" key))]
                   (when-not button
                     (throw (ex-info "Calculator key was not found" {:key key})))
                   (.fire button))))

(defn- smoke-test
  "Enter 2 + 3.5 and verify the displayed result before exiting."
  []
  (future
    (try
      (Thread/sleep 3000)
      (doseq [key ["digit-2" "add" "digit-3" "decimal" "digit-5" "equals"]]
        (click-key key))
      (let [text (on-fx-thread #(.getText ^Label (.lookup (root) "#display")))]
        (println "Smoke test:" text)
        (System/exit (if (= "5.5" text) 0 1)))
      (catch Throwable t
        (binding [*out* *err*]
          (println "Smoke test failed:" (.getMessage t)))
        (System/exit 1)))))

(defn app-start [_ _stage]
  ((requiring-resolve 'calc.infra.ui/start!))
  (when (System/getenv "CLJFX_CALC_SMOKE_TEST")
    (smoke-test)))

(defn -main [& args]
  (System/setProperty "cljfx.skip-javafx-initialization" "true")
  (Application/launch (Class/forName "launcher.CalcApp") (into-array String args)))
