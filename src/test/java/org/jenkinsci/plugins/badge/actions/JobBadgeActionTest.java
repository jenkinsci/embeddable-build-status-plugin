/*
 * The MIT License
 *
 * Copyright 2023 Mark Waite.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package org.jenkinsci.plugins.badge.actions;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;

import hudson.model.FreeStyleProject;
import hudson.model.Result;
import java.util.Random;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class JobBadgeActionTest {

    private static JenkinsRule j;

    private static final Random random = new Random();

    private static final String NOT_BUILT_JOB_NAME = "not-built-job-" + random.nextInt(10000);
    private static JobBadgeAction notBuiltAction;

    private static final String SUCCESSFUL_JOB_NAME = "successful-job-" + random.nextInt(10000);
    private static JobBadgeAction successfulAction;

    @BeforeAll
    static void createAction(JenkinsRule rule) throws Exception {
        j = rule;
        /* Build a job for assertions on successful jobs */
        FreeStyleProject successfulJob = j.createFreeStyleProject(SUCCESSFUL_JOB_NAME);
        j.buildAndAssertStatus(Result.SUCCESS, successfulJob);
        successfulAction = new JobBadgeAction(successfulJob);

        /* Define a job and do not build it for assertions on jobs that have not been built */
        FreeStyleProject notBuiltJob = j.createFreeStyleProject(NOT_BUILT_JOB_NAME);
        notBuiltAction = new JobBadgeAction(notBuiltJob);
    }

    @Test
    void testBadgeStatusIcon() throws Exception {
        checkBadgeStatus("icon");
    }

    @Test
    void testBadgeStatusIconSvg() throws Exception {
        checkBadgeStatus("icon.svg");
    }

    @Test
    void testBadgeStatusIconWithBuild() throws Exception {
        checkBadgeStatus("icon", 1);
    }

    @Test
    void testBadgeStatusIconSvgWithBuild() throws Exception {
        checkBadgeStatus("icon.svg", 1);
    }

    @Test
    void testBadgeWithNonAsciiSubject() throws Exception {
        JobBadgeAction action = new JobBadgeAction(successfulAction.project);

        String jenkinsUrl = j.getURL().toString() + "job/" + action.getUrlEncodedFullName() + "/badge/icon";

        // "läuft" URL-encoded as l%C3%A4uft
        String badgeUrl = jenkinsUrl + "?subject=" + "l%C3%A4uft";

        try (JenkinsRule.WebClient webClient = j.createWebClient()) {
            JenkinsRule.JSONWebResponse json = webClient.getJSON(badgeUrl);
            String result = json.getContentAsString();

            assertThat(result, containsString("läuft"));
            assertThat(result, not(containsString("&auml;")));
        }
    }

    @Test
    void testBadgeWithXmlSpecialCharacterSubject() throws Exception {
        JobBadgeAction action = new JobBadgeAction(successfulAction.project);

        String jenkinsUrl = j.getURL().toString() + "job/" + action.getUrlEncodedFullName() + "/badge/icon";

        // "a<b" URL-encoded as a%3Cb
        String badgeUrl = jenkinsUrl + "?subject=" + "a%3Cb";

        try (JenkinsRule.WebClient webClient = j.createWebClient()) {
            JenkinsRule.JSONWebResponse json = webClient.getJSON(badgeUrl);
            String result = json.getContentAsString();

            assertThat(result, containsString("a&lt;b"));
            assertThat(result, not(containsString("a<b")));
        }
    }

    @Test
    void testBadgeWithNonAsciiStatus() throws Exception {
        JobBadgeAction action = new JobBadgeAction(successfulAction.project);

        String jenkinsUrl = j.getURL().toString() + "job/" + action.getUrlEncodedFullName() + "/badge/icon";

        // "größer" URL-encoded as gr%C3%B6%C3%9Fer
        String badgeUrl = jenkinsUrl + "?status=" + "gr%C3%B6%C3%9Fer";

        try (JenkinsRule.WebClient webClient = j.createWebClient()) {
            JenkinsRule.JSONWebResponse json = webClient.getJSON(badgeUrl);
            String result = json.getContentAsString();

            assertThat(result, containsString("größer"));
            assertThat(result, not(containsString("&ouml;")));
            assertThat(result, not(containsString("&szlig;")));
        }
    }

    @Test
    void testBadgeWithXmlSpecialCharacterStatus() throws Exception {
        JobBadgeAction action = new JobBadgeAction(successfulAction.project);

        String jenkinsUrl = j.getURL().toString() + "job/" + action.getUrlEncodedFullName() + "/badge/icon";

        // "c<d" URL-encoded as c%3Cd
        String badgeUrl = jenkinsUrl + "?status=" + "c%3Cd";

        try (JenkinsRule.WebClient webClient = j.createWebClient()) {
            JenkinsRule.JSONWebResponse json = webClient.getJSON(badgeUrl);
            String result = json.getContentAsString();

            assertThat(result, containsString("c&lt;d"));
            assertThat(result, not(containsString("c<d")));
        }
    }

    private void checkBadgeStatus(String lastComponent) throws Exception {
        checkBadgeStatus(lastComponent, null);
    }

    private void checkBadgeStatus(String lastComponent, Integer build) throws Exception {
        // Create an instance of JobBadgeAction
        JobBadgeAction action = new JobBadgeAction(successfulAction.project);

        String link = "https://jenkins.io";
        String status = "my-status-" + random.nextInt();
        String subject = "my-subject-" + random.nextInt();
        String[] styles = {"plastic", "flat", "flat-square"};
        String style = styles[random.nextInt(styles.length)];
        String expectedStyle;
        String unexpectedStyle = switch (style) {
            case "plastic" -> {
                expectedStyle = "<stop offset=\".1\"";
                yield " fill=\"white\" fill-opacity=\"0.1\"/>";
            }
            case "flat" -> {
                expectedStyle = "<linearGradient id=\"a\" x2=\"0\" y2=\"100%\">";
                yield "<stop offset=\".1\"";
            }
            case "flat-square" -> {
                expectedStyle = " fill=\"white\" fill-opacity=\"0.1\"/>";
                yield "fill-opacity=\".3\">" + subject + "</text>";
            }
            default -> {
                expectedStyle = "not-a-valid-style";
                yield "never-should-be-used";
            }
        };

        // Get the Jenkins URL
        String jenkinsUrl = j.getURL().toString() + "job/" + action.getUrlEncodedFullName() + "/badge/" + lastComponent;
        String badgeUrl = jenkinsUrl + "?subject=" + subject;
        if (build != null) {
            badgeUrl = badgeUrl + "&build=" + build;
        }
        badgeUrl = badgeUrl + "&status=" + status;
        badgeUrl = badgeUrl + "&link=" + link;
        badgeUrl = badgeUrl + "&style=" + style;

        // Constant strings below do not affect result
        badgeUrl = badgeUrl + "&color=orange";
        badgeUrl = badgeUrl + "&config=my-config";
        badgeUrl = badgeUrl + "&animatedOverlayColor=yellow";

        // Check the badge for a job that has been built and run
        try (JenkinsRule.WebClient webClient = j.createWebClient()) {
            JenkinsRule.JSONWebResponse json = webClient.getJSON(badgeUrl);
            String result = json.getContentAsString();

            assertThat(result, containsString("<svg "));
            assertThat(result, containsString(link));
            assertThat(result, containsString(status));
            assertThat(result, containsString(subject));
            assertThat("For style " + style, result, containsString(expectedStyle));
            assertThat("For style " + style, result, not(containsString(unexpectedStyle)));
        }
    }

    @Test
    void testGetIconFileName() {
        assertThat(notBuiltAction.getIconFileName(), is(nullValue()));
        assertThat(successfulAction.getIconFileName(), is(nullValue()));
    }

    @Test
    void testGetIconClassName() {
        assertThat(notBuiltAction.getIconClassName(), is("symbol-shield-outline plugin-ionicons-api"));
        assertThat(successfulAction.getIconClassName(), is("symbol-shield-outline plugin-ionicons-api"));
    }

    @Test
    void testGetDisplayName() {
        assertThat(notBuiltAction.getDisplayName(), is("Embeddable Build Status"));
        assertThat(successfulAction.getDisplayName(), is("Embeddable Build Status"));
    }

    @Test
    void testGetUrlName() {
        assertThat(notBuiltAction.getUrlName(), is("badge"));
        assertThat(successfulAction.getUrlName(), is("badge"));
    }

    @Test
    void testGetUrl() {
        assertThat(notBuiltAction.getUrl(), is(""));
        assertThat(successfulAction.getUrl(), is(""));
    }

    @Test
    void testGetUrlEncodedFullName() {
        assertThat(notBuiltAction.getUrlEncodedFullName(), is(NOT_BUILT_JOB_NAME));
        assertThat(successfulAction.getUrlEncodedFullName(), is(SUCCESSFUL_JOB_NAME));
        assertThat(new JobBadgeAction(null).getUrlEncodedFullName(), is("null-project-no-url-encoded-fullName"));
    }

    @Test
    void testDoText() {
        assertThat(notBuiltAction.doText(), is("Not built"));
        assertThat(successfulAction.doText(), is("Success"));
    }

    @Test
    void testDoTextOverHttp() throws Exception {
        try (JenkinsRule.WebClient webClient = j.createWebClient()) {
            String successfulUrl =
                    j.getURL().toString() + "job/" + successfulAction.getUrlEncodedFullName() + "/badge/text";
            assertThat(webClient.getJSON(successfulUrl).getContentAsString(), is("Success"));
            String notBuiltUrl =
                    j.getURL().toString() + "job/" + notBuiltAction.getUrlEncodedFullName() + "/badge/text";
            assertThat(webClient.getJSON(notBuiltUrl).getContentAsString(), is("Not built"));
        }
    }

    @Test
    void testGetNumber() {
        assertThat(notBuiltAction.getNumber(), is(nullValue()));
        assertThat(successfulAction.getNumber(), is(nullValue()));
    }

    @Test
    void testBadgePagePublicMarkdownHasNoBuildNumber() throws Exception {
        String jenkinsUrl = j.getURL().toString();
        String pageUrl = jenkinsUrl + "job/" + successfulAction.getUrlEncodedFullName() + "/badge/";
        String expectedPublicBadgeUrl = jenkinsUrl + "buildStatus/icon?job=" + successfulAction.getUrlEncodedFullName();
        String expectedPublicTextUrl = jenkinsUrl + "buildStatus/text?job=" + successfulAction.getUrlEncodedFullName();

        try (JenkinsRule.WebClient webClient = j.createWebClient()) {
            webClient.setJavaScriptEnabled(false);
            String html = webClient.getPage(pageUrl).getWebResponse().getContentAsString();

            assertThat(html, containsString("data-public-badge-url=\"" + expectedPublicBadgeUrl + "\""));
            assertThat(html, containsString("data-public-text-url=\"" + expectedPublicTextUrl + "\""));
        }
    }
}
