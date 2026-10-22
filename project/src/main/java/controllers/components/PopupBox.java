package controllers.components;

import javafx.scene.layout.VBox;

public abstract class PopupBox extends VBox {
    public PopupBox(){
        getStyleClass().add("popup-box");
    }
}
