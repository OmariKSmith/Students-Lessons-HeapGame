module com.javaschool.heapgame {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.heapgame to javafx.fxml;
    exports com.heapgame;
}