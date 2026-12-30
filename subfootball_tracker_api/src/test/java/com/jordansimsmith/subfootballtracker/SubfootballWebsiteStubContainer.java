package com.jordansimsmith.subfootballtracker;

import com.jordansimsmith.http.HttpStubContainer;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class SubfootballWebsiteStubContainer
    extends HttpStubContainer<SubfootballWebsiteStubContainer> {

  public SubfootballWebsiteStubContainer() {
    super(
        "test.properties",
        "subfootballwebsitestub.image.name",
        "subfootballwebsitestub.image.loader",
        "/opt/code/subfootball-website-stub/subfootball-website-stub-server_deploy.jar",
        "com.jordansimsmith.subfootballtracker.SubfootballWebsiteStubServer",
        "/register",
        "subfootball-stub");
  }
}
