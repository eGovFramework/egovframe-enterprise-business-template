package egovframework.let.uat.uia.web;

import java.util.Map;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.egovframe.rte.fdl.security.userdetails.util.EgovUserDetailsHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import egovframework.com.cmm.EgovMessageSource;
import egovframework.com.cmm.LoginVO;
import egovframework.let.sym.log.clg.service.EgovLoginLogService;
import egovframework.let.sym.log.clg.service.LoginLog;
import egovframework.let.uat.uap.service.EgovLoginPolicyService;
import egovframework.let.uat.uap.service.LoginPolicyVO;
import egovframework.let.utl.sim.service.EgovClntInfo;

/**
 * 일반 로그인을 처리하는 컨트롤러 클래스
 * <p>
 * 로그인 폼(id/password)은 {@code /uat/uia/actionSecurityLogin.do} 로 전송되고, 이 컨트롤러가
 * 로그인정책(IP 접속제한)을 확인한 뒤 Spring Security 의 {@link UsernamePasswordAuthenticationFilter}
 * 를 호출한다. 비밀번호 검증은 Spring Security(DaoAuthenticationProvider + BCryptPasswordEncoder,
 * context-security.xml 의 {@code hash="bcrypt"})가 수행하며, 성공/실패 후 이동은
 * {@code defaultTargetUrl} / {@code loginFailureUrl} 설정을 따른다.
 * </p>
 *
 * <pre>
 * 2009.03.06 박지욱 최초 생성
 * 2011.08.31 JJY 경량환경 템플릿 커스터마이징버전 생성
 * 2026.11.27 유지보수 폼 로그인 필터가 이 컨트롤러를 거친 요청만 인증하도록 제한 (로그인정책 우회 조치)
 * </pre>
 *
 * @author 공통서비스 개발팀 박지욱
 * @since 2009.03.06
 */
@Controller
public class EgovLoginController {

	private static final Logger LOGGER = LoggerFactory.getLogger(EgovLoginController.class);

	/** 실행환경 보안 모듈(egov-security)의 폼 로그인 파라미터명 */
	private static final String SECURITY_USERNAME_PARAM = "egov_security_username";
	private static final String SECURITY_PASSWORD_PARAM = "egov_security_password";

	/** 로그인 대상 사용자 구분(업무사용자). jdbcUsersByUsernameQuery 의 접두어와 동일해야 한다. */
	private static final String USER_SE = "USR";

	/**
	 * 컨트롤러가 사전 검증(로그인정책 : IP 접속제한)을 마친 요청에만 설정하는 요청 속성.
	 * 폼 로그인 필터는 이 속성이 있는 요청만 인증 처리하므로 외부에서 필터 URL(/login 등)로 직접 POST 하여
	 * 사전 검증을 우회할 수 없다.
	 */
	private static final String LOGIN_BRIDGE_ATTRIBUTE = EgovLoginController.class.getName() + ".SECURITY_LOGIN";

	/** 로그아웃 후 이동 경로 (context-security.xml logoutSuccessUrl 과 동일) */
	private static final String LOGOUT_SUCCESS_PATH = "/uat/uia/egovLoginUsr.do";

	@Resource(name = "egovMessageSource")
	EgovMessageSource egovMessageSource;

	@Resource(name = "egovLoginPolicyService")
	private EgovLoginPolicyService egovLoginPolicyService;

	@Resource(name = "EgovLoginLogService")
	private EgovLoginLogService loginLogService;

	/** Spring Security 폼 로그인 필터(Root Context) 조회용 */
	@Autowired
	private ApplicationContext applicationContext;

	/** 폼 로그인 필터 (인증 대상 요청 매처 설정 완료) */
	private volatile UsernamePasswordAuthenticationFilter loginFilter;

	/**
	 * 기동 시점에 폼 로그인 필터의 인증 대상을 이 컨트롤러를 거친 요청으로 제한한다.
	 * (첫 로그인 전에 필터 기본 URL 로 직접 인증하는 것을 막기 위해 요청 시점이 아닌 기동 시점에 설정)
	 */
	@PostConstruct
	public void initLoginFilter() {
		getLoginFilter();
	}

	/**
	 * 로그인 화면으로 들어간다
	 */
	@RequestMapping(value = "/uat/uia/egovLoginUsr.do")
	public String loginUsrView(@ModelAttribute("loginVO") LoginVO loginVO, HttpServletRequest request,
			HttpServletResponse response, ModelMap model) throws Exception {
		// 로그인 실패 리다이렉트(loginFailureUrl)
		if (request.getParameter("login_error") != null) {
			model.addAttribute("message", egovMessageSource.getMessage("fail.common.login"));
		}

		String message = request.getParameter("loginMessage");
		if (message != null) {
			if ("expired".equals(message)) {
				model.addAttribute("message", egovMessageSource.getMessage("fail.common.login"));
			} else {
				model.addAttribute("message", message);
			}
		}
		return "uat/uia/EgovLoginUsr";
	}

	/**
	 * 일반(스프링 시큐리티) 로그인을 처리한다.
	 * 로그인정책(IP 접속제한) 확인 후 Spring Security 인증 필터를 호출한다.
	 * 인증 성공 시 defaultTargetUrl, 실패 시 loginFailureUrl 로 리다이렉트된다.
	 */
	@RequestMapping(value = "/uat/uia/actionSecurityLogin.do", method = RequestMethod.POST)
	public String actionSecurityLogin(@ModelAttribute("loginVO") LoginVO loginVO, HttpServletRequest request,
			HttpServletResponse response, ModelMap model) throws Exception {

		String id = loginVO.getId();
		String password = loginVO.getPassword();
		if (!StringUtils.hasText(id) || !StringUtils.hasText(password)) {
			model.addAttribute("message", egovMessageSource.getMessage("fail.common.login"));
			return "uat/uia/EgovLoginUsr";
		}
		id = id.trim();

		// 1. 로그인정책(IP 접속제한) 확인
		String userIp = EgovClntInfo.getClntIP(request);
		if (!isLoginPolicyAllowed(id, userIp)) {
			model.addAttribute("message", egovMessageSource.getMessage("fail.common.login"));
			return "uat/uia/EgovLoginUsr";
		}

		// 2. Spring Security 인증 (비밀번호 검증 : DaoAuthenticationProvider + BCryptPasswordEncoder)
		UsernamePasswordAuthenticationFilter springSecurity = getLoginFilter();
		if (springSecurity == null) {
			throw new IllegalStateException("No AuthenticationProcessingFilter");
		}

		SecurityContextHolder.clearContext();
		request.setAttribute(LOGIN_BRIDGE_ATTRIBUTE, Boolean.TRUE);
		try {
			springSecurity.doFilter(new RequestWrapperForSecurity(request, USER_SE + id, password), response, null);
		} finally {
			request.removeAttribute(LOGIN_BRIDGE_ATTRIBUTE);
		}

		// 3. 인증 결과 → 세션 loginVO 동기화 및 로그인 로그
		syncLoginSession(request, userIp);

		// 응답(리다이렉트)은 Spring Security 의 성공/실패 핸들러가 처리한다.
		return null;
	}

	/**
	 * 로그인 후 메인화면으로 들어간다
	 */
	@RequestMapping(value = "/uat/uia/actionMain.do")
	public String actionMain(ModelMap model) throws Exception {
		Boolean isAuthenticated = EgovUserDetailsHelper.isAuthenticated();
		if (!isAuthenticated) {
			model.addAttribute("message", egovMessageSource.getMessage("fail.common.login"));
			return "uat/uia/EgovLoginUsr";
		}

		return "redirect:/cmm/main/mainPage.do";
	}

	/**
	 * 로그아웃한다.
	 * 화면의 로그아웃 폼은 Spring Security LogoutFilter(POST /egov_security_logout)를 직접 호출하며,
	 * 이 핸들러는 동일한 처리를 수행하는 보조 경로이다.
	 */
	@RequestMapping(value = "/uat/uia/actionLogout.do", method = RequestMethod.POST)
	public String actionLogout(HttpServletRequest request, HttpServletResponse response) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		new SecurityContextLogoutHandler().logout(request, response, authentication);
		return "redirect:" + LOGOUT_SUCCESS_PATH;
	}

	/**
	 * 폼 로그인 필터를 조회하고, 이 컨트롤러가 사전 검증한 요청만 인증하도록 요청 매처와 파라미터명을 설정한다.
	 */
	private UsernamePasswordAuthenticationFilter getLoginFilter() {
		UsernamePasswordAuthenticationFilter filter = loginFilter;
		if (filter != null) {
			return filter;
		}
		synchronized (this) {
			if (loginFilter != null) {
				return loginFilter;
			}
			Map<String, UsernamePasswordAuthenticationFilter> beans = BeanFactoryUtils
					.beansOfTypeIncludingAncestors(applicationContext, UsernamePasswordAuthenticationFilter.class);
			if (beans.isEmpty()) {
				return null;
			}
			filter = beans.values().iterator().next();
			filter.setUsernameParameter(SECURITY_USERNAME_PARAM);
			filter.setPasswordParameter(SECURITY_PASSWORD_PARAM);
			filter.setRequiresAuthenticationRequestMatcher(new RequestMatcher() {
				@Override
				public boolean matches(HttpServletRequest request) {
					return Boolean.TRUE.equals(request.getAttribute(LOGIN_BRIDGE_ATTRIBUTE));
				}
			});
			loginFilter = filter;
			return filter;
		}
	}

	private boolean isLoginPolicyAllowed(String emplyrId, String userIp) {
		try {
			LoginPolicyVO loginPolicyVO = new LoginPolicyVO();
			loginPolicyVO.setEmplyrId(emplyrId);
			loginPolicyVO = egovLoginPolicyService.selectLoginPolicy(loginPolicyVO);

			if (loginPolicyVO != null && "Y".equals(loginPolicyVO.getLmttAt())) {
				return userIp.equals(loginPolicyVO.getIpInfo());
			}
			return true;
		} catch (Exception e) {
			LOGGER.error("Login policy check failed", e);
			return false;
		}
	}

	/**
	 * 인증에 성공한 경우 세션에 loginVO 를 담고 로그인 로그를 남긴다.
	 */
	private void syncLoginSession(HttpServletRequest request, String userIp) {
		if (!Boolean.TRUE.equals(EgovUserDetailsHelper.isAuthenticated())) {
			return;
		}
		Object principal = EgovUserDetailsHelper.getAuthenticatedUser();
		if (!(principal instanceof LoginVO)) {
			return;
		}
		LoginVO loginVO = (LoginVO) principal;
		loginVO.setIp(userIp);

		HttpSession session = request.getSession();
		session.setAttribute("loginVO", loginVO);

		LoginLog loginLog = new LoginLog();
		loginLog.setLoginId(loginVO.getUniqId());
		loginLog.setLoginIp(userIp);
		loginLog.setLoginMthd("I"); // 로그인:I, 로그아웃:O
		loginLog.setErrOccrrAt("N");
		loginLog.setErrorCode("");
		try {
			loginLogService.logInsertLoginLog(loginLog);
		} catch (Exception e) {
			LOGGER.warn("Login log insert failed", e);
		}
	}

	/**
	 * 로그인 폼 파라미터(id, password)를 Spring Security 폼 로그인 파라미터(egov_security_username/password)로 변환한다.
	 */
	private static final class RequestWrapperForSecurity extends HttpServletRequestWrapper {

		private final String username;
		private final String password;

		RequestWrapperForSecurity(HttpServletRequest request, String username, String password) {
			super(request);
			this.username = username;
			this.password = password;
		}

		@Override
		public String getParameter(String name) {
			if (SECURITY_USERNAME_PARAM.equals(name)) {
				return username;
			}
			if (SECURITY_PASSWORD_PARAM.equals(name)) {
				return password;
			}
			return super.getParameter(name);
		}
	}

}
