package com.alejandria.bookstore.dto;

public class StockAdjustmentDTO {
    private Integer delta;

    public StockAdjustmentDTO() {
    }

    public Integer getDelta() {
        return delta;
    }

    public void setDelta(Integer delta) {
        this.delta = delta;
    }
}