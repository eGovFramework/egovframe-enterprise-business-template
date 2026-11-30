package egovframework.let.uat.uia.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.UUID;

import javax.servlet.Filter;
import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ContextHierarchy;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * 헤더 logoutForm 과 같은 POST(CSRF 토큰 포함) 로그아웃으로 인증이 해제되는지 확인한다.
 *
 * <p>실제 루트(context-security.xml 포함)·서블릿 컨텍스트를 띄우고 HSQL 인메모리 DB 를 사용한다.
 * web.xml 과 같이 springSecurityFilterChain 을 거쳐 요청한다. 비밀번호는 테스트마다 임의로 만들어 DB 에만 넣고,
 * 끝나면 원래 값으로 되돌린다.</p>
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
// 테스트용 @Configuration(EgovTestAbstractSpring 등)이 루트 스캔에 잡히지 않도록 한다
@ActiveProfiles("web-integration")
@ContextHierarchy({
		@ContextConfiguration(name = "root", locations = "classpath*:egovframework/spring/com/context-*.xml"),
		@ContextConfiguration(name = "action",
				locations = "file:src/main/webapp/WEB-INF/config/egovframework/springmvc/egov-com-servlet.xml") })
class EgovLogoutIntegrationTest {

	private static final String LOGIN_ID = "admin";
	private static final String SECURITY_CONTEXT = "SPRING_SECURITY_CONTEXT";
	private static final String LOGOUT_SUCCESS_URL = "/uat/uia/egovLoginUsr.do";

	@Autowired
	private WebApplicationContext context;

	private MockMvc mockMvc;
	private JdbcTemplate jdbcTemplate;
	private String originalPasswordHash;
	private String password;

	@BeforeEach
	void setUp() {
		Filter securityFilterChain = context.getBean("springSecurityFilterChain", Filter.class);
		mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilterChain).build();

		jdbcTemplate = new JdbcTemplate(context.getBean("egov.dataSource", DataSource.class));
		originalPasswordHash = jdbcTemplate.queryForObject(
				"SELECT PASSWORD FROM LETTNEMPLYRINFO WHERE EMPLYR_ID = ?", String.class, LOGIN_ID);
		password = UUID.randomUUID().toString();
		jdbcTemplate.update("UPDATE LETTNEMPLYRINFO SET PASSWORD = ? WHERE EMPLYR_ID = ?",
				new BCryptPasswordEncoder().encode(password), LOGIN_ID);
		jdbcTemplate.update("DELETE FROM LETTNLOGINPOLICY WHERE EMPLYR_ID = ?", LOGIN_ID);
	}

	@AfterEach
	void tearDown() {
		jdbcTemplate.update("UPDATE LETTNEMPLYRINFO SET PASSWORD = ? WHERE EMPLYR_ID = ?", originalPasswordHash,
				LOGIN_ID);
	}

	@Test
	@DisplayName("헤더 logoutForm 과 같은 POST /egov_security_logout(CSRF 토큰 포함)으로 인증이 해제된다")
	void logoutFormLogsOut() throws Exception {
		assertLogout("/egov_security_logout");
	}

	@Test
	@DisplayName("보조 경로 POST /uat/uia/actionLogout.do(CSRF 토큰 포함)로도 인증이 해제된다")
	void actionLogoutLogsOut() throws Exception {
		assertLogout("/uat/uia/actionLogout.do");
	}

	private void assertLogout(String logoutUrl) throws Exception {
		MockHttpSession session = login();

		CsrfToken token = csrfToken("/cmm/main/mainPage.do", session);
		MvcResult result = mockMvc.perform(post(logoutUrl).session(session).with(remote())
				.param(token.getParameterName(), token.getToken())).andReturn();

		assertEquals(LOGOUT_SUCCESS_URL, result.getResponse().getRedirectedUrl());
		assertTrue(session.isInvalid() || session.getAttribute(SECURITY_CONTEXT) == null,
				"로그아웃 후에도 인증 정보가 세션에 남아 있다");
	}

	/** 로그인 화면 폼과 같은 요청(id/password + CSRF 토큰)으로 로그인하고, 인증된 세션을 돌려준다. */
	private MockHttpSession login() throws Exception {
		MockHttpSession session = new MockHttpSession();
		CsrfToken token = csrfToken("/uat/uia/egovLoginUsr.do", session);
		MvcResult result = mockMvc.perform(post("/uat/uia/actionSecurityLogin.do").session(session).with(remote())
				.param(token.getParameterName(), token.getToken())
				.param("id", LOGIN_ID).param("password", password)).andReturn();
		// 세션 고정 보호 : 로그인 성공 시 기존 세션은 무효화되고 새 세션이 만들어진다
		assertTrue(session.isInvalid(), "로그인 후 기존 세션이 교체되지 않았다 (세션 고정 보호)");
		MockHttpSession authenticated = (MockHttpSession) result.getRequest().getSession(false);
		assertNotNull(authenticated, "로그인 후 세션이 없다");
		assertNotNull(authenticated.getAttribute(SECURITY_CONTEXT), "로그아웃 확인 전 로그인이 되지 않았다");
		return authenticated;
	}

	private CsrfToken csrfToken(String pageUrl, MockHttpSession session) throws Exception {
		MvcResult page = mockMvc.perform(get(pageUrl).session(session).with(remote())).andReturn();
		CsrfToken token = (CsrfToken) page.getRequest().getAttribute(CsrfToken.class.getName());
		assertNotNull(token, pageUrl + " 요청에서 CSRF 토큰을 받지 못했다");
		return token;
	}

	private static RequestPostProcessor remote() {
		return new RequestPostProcessor() {
			@Override
			public MockHttpServletRequest postProcessRequest(MockHttpServletRequest request) {
				request.setRemoteAddr("127.0.0.1");
				return request;
			}
		};
	}
}
