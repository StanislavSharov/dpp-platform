package com.stanislavsharov.dpp;

public class ProductExample {
    private String name;
    private String identifier;
    private int price;

    public  ProductExample(String name, String identifier, int price){
        this.name = name;
        this.identifier = identifier;
        this.price = price;
    }

    public void getDisplayName() {
        System.out.println(this.name + " (" + this.identifier + ")");
    }

}

