(ns calc.ui-test
  (:require [calc.core.calculator :as calculator]
            [calc.infra.ui :as ui]
            [cljfx.api :as fx]
            [clojure.test :refer [deftest is testing]])
  (:import [javafx.application Platform]
           [javafx.scene Parent]
           [javafx.scene.control Button Label]
           [javafx.scene.paint Color]
           [javafx.stage Stage]))

(defn- on-fx-thread [f]
  (let [result (promise)]
    (Platform/runLater #(deliver result (try {:value (f)} (catch Throwable t {:error t}))))
    (let [outcome (deref result 10000 ::timeout)]
      (when (= ::timeout outcome)
        (throw (ex-info "Timed out waiting for JavaFX" {})))
      (if-let [error (:error outcome)]
        (throw error)
        (:value outcome)))))

(defn- close-enough? [a b]
  (< (Math/abs (- (double a) (double b))) 2.0))

(defn- measure-layout [^Stage stage]
  (let [^Parent root (.getRoot (.getScene stage))
        _ (.applyCss root)
        _ (.layout root)
        button (fn [id]
                 (or (.lookup root (str "#" id))
                     (throw (ex-info "Missing calculator button" {:id id}))))
        ids [["clear" "clear-entry" "backspace" "percent"]
             ["digit-7" "digit-8" "digit-9" "divide"]
             ["digit-4" "digit-5" "digit-6" "multiply"]
             ["digit-1" "digit-2" "digit-3" "subtract"]
             ["sign" "digit-0" "decimal" "add"]]
        rows (mapv (fn [row]
                     (mapv (fn [id]
                             (let [^Button node (button id)
                                   bounds (.localToScene node (.getBoundsInLocal node))]
                               {:x (.getMinX bounds)
                                :y (.getMinY bounds)
                                :width (.getWidth node)
                                :height (.getHeight node)}))
                           row))
                   ids)
        ^Button equals (button "equals")
        equals-bounds (.localToScene equals (.getBoundsInLocal equals))
        ^Label display (.lookup root "#display")
        display-bounds (.localToScene display (.getBoundsInLocal display))
        background (.getBackground display)
        border (.getBorder display)]
    {:rows rows
     :equals {:x (.getMinX equals-bounds)
              :y (.getMinY equals-bounds)
              :width (.getWidth equals)
              :height (.getHeight equals)}
     :display {:x (.getMinX display-bounds)
               :y (.getMinY display-bounds)
               :width (.getWidth display)
               :height (.getHeight display)
               :background? (boolean (and background (seq (.getFills background))
                                          (let [fill (.getFill (first (.getFills background)))]
                                            (and (instance? Color fill)
                                                 (pos? (.getOpacity ^Color fill))))))
               :border? (boolean (and border (seq (.getStrokes border))))}
     :root-width (.getWidth (.getLayoutBounds root))
     :root-height (.getHeight (.getLayoutBounds root))}))

(defn- resize-and-measure [^Stage stage width height]
  (on-fx-thread #(do (.setWidth stage width) (.setHeight stage height)))
  (Thread/sleep 500)
  (on-fx-thread #(measure-layout stage)))

(deftest keypad-resizes
  (let [component (on-fx-thread #(fx/create-component
                                  (ui/root calculator/initial-state)
                                  {:fx.opt/map-event-handler ui/handle}))
        ^Stage stage (fx/instance component)]
    (try
      (let [layouts (mapv (fn [[width height]]
                            (resize-and-measure stage width height))
                          [[280 340] [700 700] [850 450] [320 400]])]
        (doseq [{:keys [rows equals display root-width root-height]} layouts]
          (testing (str "layout within " root-width " x " root-height)
            (let [buttons (mapcat identity rows)
                  first-button (ffirst rows)
                  last-button (last (first rows))]
              (is (every? #(close-enough? (:width first-button) (:width %)) buttons))
              (is (every? #(close-enough? (:height first-button) (:height %)) buttons))
              (is (close-enough? (:height first-button) (:height equals)))
              (is (close-enough? (:x first-button) (:x equals)))
              (is (close-enough? (+ (:x last-button) (:width last-button))
                                 (+ (:x equals) (:width equals))))
              (is (close-enough? (- root-width 16)
                                 (+ (:x equals) (:width equals))))
              (is (close-enough? (- root-height 16)
                                 (+ (:y equals) (:height equals))))
              (is (:background? display))
              (is (:border? display))
              (is (close-enough? (:x first-button) (:x display)))
              (is (close-enough? (:width equals) (:width display)))
              (is (< (+ (:y display) (:height display)) (:y first-button)))
              (is (every? true?
                          (for [row rows
                                [reference actual] (map vector (first rows) row)]
                            (close-enough? (:x reference) (:x actual)))))
              (is (every? true?
                          (for [row rows
                                button row]
                            (close-enough? (:y (first row)) (:y button)))))
              (is (every? true?
                          (for [[upper lower] (partition 2 1 (conj rows [equals]))]
                            (< (+ (:y (first upper)) (:height (first upper)))
                               (:y (first lower)))))))))
        (testing "buttons grow when the window grows"
          (let [small (ffirst (:rows (first layouts)))
                large (ffirst (:rows (second layouts)))]
            (is (> (:width large) (:width small)))
            (is (> (:height large) (:height small)))))
        (testing "buttons still handle actions after resizing"
          (reset! ui/*state calculator/initial-state)
          (on-fx-thread
           #(doseq [id ["digit-8" "divide" "digit-2" "equals"]]
              (let [^Button button (.lookup (.getRoot (.getScene stage)) (str "#" id))]
                (.fire button))))
          (is (= "4" (:display @ui/*state)))
          (on-fx-thread
           #(let [^Button button (.lookup (.getRoot (.getScene stage)) "#backspace")]
              (.fire button)))
          (is (= "0" (:display @ui/*state)))))
      (finally
        (on-fx-thread #(fx/delete-component component))))))

(defn -main [& _]
  (let [result (clojure.test/run-tests 'calc.ui-test)]
    (Platform/exit)
    (shutdown-agents)
    (System/exit (if (pos? (+ (:fail result) (:error result))) 1 0))))
