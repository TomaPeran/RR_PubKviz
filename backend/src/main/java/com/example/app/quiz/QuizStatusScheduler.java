package com.example.app.quiz;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Periodički zatvara kvizove koje organizator nije pokrenuo u roku nakon zakazanog početka (open -> closed). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class QuizStatusScheduler {

    private static final Logger log = LoggerFactory.getLogger(QuizStatusScheduler.class);

    private final QuizService quizService;

    public QuizStatusScheduler(QuizService quizService) {
        this.quizService = quizService;
    }

    /** Prvi put odmah po pokretanju aplikacije (hvata kvizove koji su istekli dok je bila ugašena), zatim svake minute. */
    @Scheduled(initialDelay = 0, fixedDelay = 60_000)
    public void closeUnstartedQuizzes() {
        int changed = quizService.closeUnstartedQuizzes();
        if (changed > 0) {
            log.info("Zatvoreno kvizova koji nisu pokrenuti u roku: {}", changed);
        }
    }
}
