package egovframework.let.uat.uia.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.net.URI;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ContextHierarchy;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import jakarta.servlet.Filter;

/**
 * 로그인정책(IP 접속제한)을 거치지 않고 Spring Security 폼 로그인으로 직접 인증할 수 없는지 확인한다.
 *
 * <p>web.xml 과 같은 순서(egovSpringSecurityLoginFilter → springSecurityFilterChain)로 실제 루트·서블릿 컨텍스트를
 * 띄우고 HSQL 인메모리 DB 를 사용한다. 비밀번호는 테스트마다 임의로 만들어 DB 에만 넣고, 끝나면 원래 값으로 되돌린다.</p>
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextHierarchy({
		@ContextConfiguration(name = "root", locations = "classpath*:egovframework/spring/com/context-*.xml"),
		@ContextConfiguration(name = "action",
				locations = "file:src/main/webapp/WEB-INF/config/egovframework/springmvc/egov-com-servlet.xml") })
class EgovLoginPolicyBypassTest {

	private static final String LOGIN_ID = "admin";
	private static final String ALLOWED_IP = "10.9.9.9";
	private static final String CLIENT_IP = "127.0.0.1";
	private static final String SUCCESS_URL = "/cmm/main/mainPage.do";
	private static final String FAILURE_URL = "/uat/uia/egovLoginUsr.do?login_error=1";

	@Autowired
	private WebApplicationContext context;

	private MockMvc mockMvc;
	private JdbcTemplate jdbcTemplate;
	private String originalPasswordHash;
	private String password;

	@BeforeEach
	void setUp() {
		Filter loginFilter = context.getBean("egovSpringSecurityLoginFilter", Filter.class);
		Filter logoutFilter = context.getBean("egovSpringSecurityLogoutFilter", Filter.class);
		Filter securityFilterChain = context.getBean("springSecurityFilterChain", Filter.class);
		mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.addFilters(loginFilter, logoutFilter, securityFilterChain).build();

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
		jdbcTemplate.update("DELETE FROM LETTNLOGINPOLICY WHERE EMPLYR_ID = ?", LOGIN_ID);
		jdbcTemplate.update("UPDATE LETTNEMPLYRINFO SET PASSWORD = ? WHERE EMPLYR_ID = ?", originalPasswordHash,
				LOGIN_ID);
	}

	@Test
	@DisplayName("정책이 없으면 로그인 화면의 정상 경로로 로그인된다")
	void normalLoginSucceeds() throws Exception {
		MockHttpSession session = new MockHttpSession();
		MvcResult result = mockMvc.perform(loginForm(URI.create("/uat/uia/actionLogin.do"), session)
				.param("id", LOGIN_ID).param("password", password)).andReturn();

		assertEquals(SUCCESS_URL, result.getResponse().getRedirectedUrl());
	}

	@Test
	@DisplayName("IP 제한 정책이 있으면 허용되지 않은 IP 의 로그인은 거부된다")
	void restrictedIpRejected() throws Exception {
		restrictLoginTo(ALLOWED_IP);
		MockHttpSession session = new MockHttpSession();
		MvcResult result = mockMvc.perform(loginForm(URI.create("/uat/uia/actionLogin.do"), session)
				.param("id", LOGIN_ID).param("password", password)).andReturn();

		assertEquals(FAILURE_URL, result.getResponse().getRedirectedUrl());
	}

	@Test
	@DisplayName("경로 일부를 퍼센트 인코딩해 로그인정책 필터를 건너뛰어도 인증되지 않는다")
	void encodedPathCannotBypassLoginPolicy() throws Exception {
		restrictLoginTo(ALLOWED_IP);
		MockHttpSession session = new MockHttpSession();
		// %61 = 'a' : Spring Security 는 디코딩한 경로로 매칭하지만 로그인정책 필터는 원본 URI 를 비교한다
		MvcResult result = mockMvc.perform(loginForm(URI.create("/uat/uia/%61ctionLogin.do"), session)
				.param("username", "USR" + LOGIN_ID).param("password", password)).andReturn();

		assertNotAuthenticated(result);
	}

	@Test
	@DisplayName("username/password 를 직접 보내도 로그인정책 필터를 거치지 않은 요청은 인증되지 않는다")
	void directSecurityParametersOnOtherPathNotAuthenticated() throws Exception {
		restrictLoginTo(ALLOWED_IP);
		MockHttpSession session = new MockHttpSession();
		MvcResult result = mockMvc.perform(loginForm(URI.create("/uat/uia/actionLogin.do/"), session)
				.param("username", "USR" + LOGIN_ID).param("password", password)).andReturn();

		assertNotAuthenticated(result);
	}

	@Test
	@DisplayName("헤더 logoutForm 과 같은 POST(CSRF 토큰 포함) 로그아웃으로 인증이 해제된다")
	void logoutFormLogsOut() throws Exception {
		MockHttpSession session = new MockHttpSession();
		mockMvc.perform(loginForm(URI.create("/uat/uia/actionLogin.do"), session)
				.param("id", LOGIN_ID).param("password", password)).andReturn();
		assertNotNull(session.getAttribute("SPRING_SECURITY_CONTEXT"), "로그아웃 확인 전 로그인이 되지 않았다");

		MvcResult page = mockMvc.perform(get("/cmm/main/mainPage.do").session(session).with(remote())).andReturn();
		CsrfToken token = (CsrfToken) page.getRequest().getAttribute(CsrfToken.class.getName());
		MvcResult result = mockMvc.perform(post("/uat/uia/actionLogout.do").session(session).with(remote())
				.param(token.getParameterName(), token.getToken())).andReturn();

		assertEquals("/uat/uia/egovLoginUsr.do", result.getResponse().getRedirectedUrl());
		assertEquals(true, session.isInvalid() || session.getAttribute("SPRING_SECURITY_CONTEXT") == null,
				"로그아웃 후에도 인증 정보가 세션에 남아 있다");
	}

	private void restrictLoginTo(String ip) {
		jdbcTemplate.update("INSERT INTO LETTNLOGINPOLICY (EMPLYR_ID, IP_INFO, DPLCT_PERM_AT, LMTT_AT) VALUES (?, ?, 'N', 'Y')",
				LOGIN_ID, ip);
	}

	/** 로그인 화면을 먼저 열어 세션 CSRF 토큰을 받은 뒤, 그 토큰으로 로그인 POST 요청을 만든다. */
	private MockHttpServletRequestBuilder loginForm(URI uri, MockHttpSession session) throws Exception {
		MvcResult page = mockMvc.perform(get("/uat/uia/egovLoginUsr.do").session(session).with(remote())).andReturn();
		CsrfToken token = (CsrfToken) page.getRequest().getAttribute(CsrfToken.class.getName());
		assertNotNull(token, "로그인 화면 요청에서 CSRF 토큰을 받지 못했다");
		return post(uri).session(session).with(remote()).param(token.getParameterName(), token.getToken());
	}

	private static org.springframework.test.web.servlet.request.RequestPostProcessor remote() {
		return request -> {
			request.setRemoteAddr(CLIENT_IP);
			return request;
		};
	}

	private static void assertNotAuthenticated(MvcResult result) {
		Object securityContext = result.getRequest().getSession().getAttribute("SPRING_SECURITY_CONTEXT");
		String redirect = result.getResponse().getRedirectedUrl();
		assertEquals(null, securityContext,
				"로그인정책을 거치지 않은 요청이 인증됐다 (redirect=" + redirect + ")");
	}
}
