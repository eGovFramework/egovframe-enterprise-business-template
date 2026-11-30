package egovframework.test;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.ImportResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StopWatch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Spring 테스트
 * 
 * @author 이백행
 * @since 2024-09-17
 */

// 다른 DB: oracle, altibase, tibero, cubrid, maria, postgres, goldilocks
@ActiveProfiles({ "mysql", "dummy" })

@ExtendWith(SpringExtension.class)
@TestMethodOrder(MethodOrderer.MethodName.class)

@Transactional

// 루트 컨텍스트의 component-scan(egovframework) 이 이 테스트용 @Configuration 을 집어 context-*.xml 을 다시 import 하면
// context-security.xml 의 http 체인이 두 번 등록돼 기동에 실패한다. 웹 통합 테스트(web-integration)에서는 스캔 대상에서 뺀다.
@Profile("!web-integration")
@Configuration

@ImportResource({

		"classpath*:egovframework/spring/com/context-*.xml",

		"classpath*:egovframework/spring/com/test-context-egovuserdetailshelper.xml",

})

@RequiredArgsConstructor
@Slf4j

public class EgovTestAbstractSpring {

	/**
	 * BeforeClass AfterClass
	 */
	private static final StopWatch STOP_WATCH = new StopWatch();

	/**
	 * Before After
	 */
	private final StopWatch stopWatch = new StopWatch();

	/**
	 * beanDefinitionNames
	 */
	private static String[] beanDefinitionNames;

	/**
	 * ApplicationContext
	 */
	@Autowired
	private ApplicationContext context;

	/**
	 * setUpBeforeClass
	 */
	@BeforeAll
	static void setUpBeforeClass() {
		STOP_WATCH.start();

		log.debug("setUpBeforeClass start");
	}

	/**
	 * tearDownAfterClass
	 */
	@AfterAll
	static void tearDownAfterClass() {
		STOP_WATCH.stop();

		if (log.isDebugEnabled()) {
			log.debug("tearDownAfterClass stop");

			log.debug("totalTimeMillis={}", STOP_WATCH.getTotalTimeMillis());
			log.debug("totalTimeSeconds={}", STOP_WATCH.getTotalTimeSeconds());
		}
	}

	/**
	 * setUp
	 */
	@BeforeEach
	void setUp() {
		stopWatch.start();

		log.debug("setUp start");

		if (beanDefinitionNames == null) {
			beanDefinitionNames = context.getBeanDefinitionNames();
			for (final String beanDefinitionName : beanDefinitionNames) {
				log.debug("beanDefinitionName={}", beanDefinitionName);
			}
			if (log.isDebugEnabled()) {
				log.debug("length={}", beanDefinitionNames.length);
			}
		}
	}

	/**
	 * tearDown
	 */
	@AfterEach
	void tearDown() {
		stopWatch.stop();

		if (log.isDebugEnabled()) {
			log.debug("tearDown stop");

			log.debug("totalTimeMillis={}", stopWatch.getTotalTimeMillis());
			log.debug("totalTimeSeconds={}", stopWatch.getTotalTimeSeconds());
		}
	}

}