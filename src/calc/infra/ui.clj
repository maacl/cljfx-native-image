(ns calc.infra.ui
  "Desktop interface with cljfx."
  (:require [cljfx.api :as fx]
            [calc.core.calculator :as calculator]))

(def *state (atom calculator/initial-state))

(defn handle [{:keys [event/type fx/event key]}]
  (when (= type ::press)
    (swap! *state calculator/press key)))

(defn- key-button [key text]
  {:fx/type :button
   :id (name key)
   :text text
   :h-box/hgrow :always
   :min-width 0
   :pref-width 64
   :max-width Double/POSITIVE_INFINITY
   :max-height Double/POSITIVE_INFINITY
   :on-action {:event/type ::press :key key}})

(defn- key-row [buttons]
  {:fx/type :h-box
   :spacing 8
   :v-box/vgrow :always
   :pref-height 44
   :max-height Double/POSITIVE_INFINITY
   :children (mapv (fn [[key text]] (key-button key text)) buttons)})

(defn root [{:keys [display]}]
  {:fx/type :stage
   :showing true
   :title "cljfx-calc"
   :min-width 280
   :min-height 340
   :scene {:fx/type :scene
           :root {:fx/type :v-box
                  :padding 16
                  :spacing 8
                  :children [{:fx/type :label
                              :id "display"
                              :text display
                              :min-width 0
                              :min-height 56
                              :max-width Double/POSITIVE_INFINITY
                              :style (str "-fx-font-size: 28px; -fx-alignment: center-right;"
                                          "-fx-padding: 8 12; -fx-background-color: white;"
                                          "-fx-background-radius: 4; -fx-border-color: #aeb7c2;"
                                          "-fx-border-radius: 4;")}
                             (key-row [[:clear "AC"] [:clear-entry "CE"]
                                       [:backspace "⌫"] [:percent "%"]])
                             (key-row [[:digit-7 "7"] [:digit-8 "8"]
                                       [:digit-9 "9"] [:divide "÷"]])
                             (key-row [[:digit-4 "4"] [:digit-5 "5"]
                                       [:digit-6 "6"] [:multiply "×"]])
                             (key-row [[:digit-1 "1"] [:digit-2 "2"]
                                       [:digit-3 "3"] [:subtract "−"]])
                             (key-row [[:sign "±"] [:digit-0 "0"]
                                       [:decimal "."] [:add "+"]])
                             (key-row [[:equals "="]])]}}})

(def renderer
  (fx/create-renderer
   :middleware (fx/wrap-map-desc #'root)
   :opts {:fx.opt/map-event-handler #'handle}))

(defn start! []
  (fx/mount-renderer *state renderer))

(defn -main [& _]
  (start!))
