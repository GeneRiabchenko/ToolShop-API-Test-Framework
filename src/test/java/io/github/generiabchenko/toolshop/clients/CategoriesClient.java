package io.github.generiabchenko.toolshop.clients;

import io.github.generiabchenko.toolshop.models.CategoryRequest;
import io.qameta.allure.Step;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

/** Client for /categories. */
public class CategoriesClient {

    private static final String CATEGORIES = "/categories";
    private static final String CATEGORY = "/categories/{categoryId}";
    private static final String TREE = "/categories/tree";

    private final RequestSpecification spec;

    public CategoriesClient(RequestSpecification spec) {
        this.spec = spec;
    }

    @Step("Get all categories")
    public Response getAll() {
        return given().spec(spec).when().get(CATEGORIES);
    }

    @Step("Get category tree")
    public Response getTree() {
        return given().spec(spec).when().get(TREE);
    }

    @Step("Get category tree by slug {slug}")
    public Response getTreeBySlug(String slug) {
        return given().spec(spec).queryParam("by_category_slug", slug).when().get(TREE);
    }

    /** There is no GET /categories/{id}; a single category is read through the tree endpoint. */
    @Step("Get category {categoryId}")
    public Response getById(String categoryId) {
        return given().spec(spec).pathParam("categoryId", categoryId).when().get(TREE + "/{categoryId}");
    }

    @Step("Search categories by \"{query}\"")
    public Response search(String query) {
        return given().spec(spec).queryParam("q", query).when().get(CATEGORIES + "/search");
    }

    @Step("Create category")
    public Response create(CategoryRequest body) {
        return given().spec(spec).body(body).when().post(CATEGORIES);
    }

    @Step("Update category {categoryId}")
    public Response update(String categoryId, CategoryRequest body) {
        return given().spec(spec).pathParam("categoryId", categoryId).body(body).when().put(CATEGORY);
    }

    @Step("Partially update category {categoryId}")
    public Response patch(String categoryId, CategoryRequest body) {
        return given().spec(spec).pathParam("categoryId", categoryId).body(body).when().patch(CATEGORY);
    }

    @Step("Delete category {categoryId}")
    public Response delete(String categoryId) {
        return given().spec(spec).pathParam("categoryId", categoryId).when().delete(CATEGORY);
    }
}
