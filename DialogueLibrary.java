import java.util.ArrayList;
import java.util.List;

/**
 * Central definition of NPC identities and English dialogue.
 * Replace any remaining TODO strings in PROFILES with the final dialogue.
 * NPC order on the map matches PROFILES; positions are defined in CampusWorld.
 */
public class DialogueLibrary {
    /** An optional player question and the NPC's follow-up answer. */
    public static class FollowUp {
        public final String question;
        public final String answer;
        public final List<FollowUp> followUps;

        public FollowUp(String question, String answer) {
            this(question, answer, new FollowUp[0]);
        }

        public FollowUp(String question, String answer, FollowUp... followUps) {
            this.question = java.util.Objects.requireNonNull(question);
            this.answer = java.util.Objects.requireNonNull(answer);
            this.followUps = List.of(followUps);
        }
    }

    /** A character topic: a player question, NPC answer, and optional follow-up branches. */
    public static class Topic {
        public final String question;
        public final String answer;
        public final List<FollowUp> followUps;

        public Topic(String question, String answer) {
            this(question, answer, new FollowUp[0]);
        }

        public Topic(String question, String answer, String followUp) {
            this(question, answer, "[TODO: Follow-up question]", followUp);
        }

        public Topic(String question, String answer, String followUpQuestion, String followUp) {
            this(question, answer, followUp == null ? new FollowUp[0]
                    : new FollowUp[]{new FollowUp(followUpQuestion, followUp)});
        }

        public Topic(String question, String answer, FollowUp... followUps) {
            this.question = java.util.Objects.requireNonNull(question);
            this.answer = java.util.Objects.requireNonNull(answer);
            this.followUps = List.of(followUps);
        }
    }

    public static class Profile {
        public final String id;
        public final String name;
        public final String role;
        public final String greeting;
        public final String farewell;
        public final String endConversationOption;
        public final List<Topic> topics;

        public Profile(String id, String name, String role,
                       String greeting, String farewell, Topic... topics) {
            this(id, name, role, greeting, farewell, "End conversation", topics);
        }

        public Profile(String id, String name, String role,
                       String greeting, String farewell, String endConversationOption, Topic... topics) {
            this.id = id;
            this.name = name;
            this.role = role;
            this.greeting = java.util.Objects.requireNonNull(greeting);
            this.farewell = java.util.Objects.requireNonNull(farewell);
            this.endConversationOption = java.util.Objects.requireNonNull(endConversationOption);
            this.topics = List.of(topics);
        }
    }

    // Complete authored profiles with a greeting, farewell, and natural player closing option,
    // supplying any of these omitted from the dialogue draft to match the character's voice.
    // Each profile also contains editable question/answer pairs.
    // FollowUp objects support sibling questions and further questions about a previous answer.
    // Separate NPC messages with a blank line (\n\n) to display individual chat bubbles.
    private static final List<Profile> PROFILES = List.of(
        new Profile("conference_1", "Alex", "Student",
            "Hi! First time at the Conference Center?",
            "Enjoy your visit!",
            "Ok, bye!",
            new Topic("What is the Conference Center used for?",
                "It hosts conferences, meetings, executive education programs, and other events at DKU."
                    + "\n\nIt has an auditorium that can seat up to 300 people, along with a ballroom and several meeting rooms.",
                new FollowUp("Can people stay here too?",
                    "Yes! The Conference Center has more than 200 guest rooms."
                        + "\n\nVisiting scholars, conference guests, and families visiting DKU can stay right here on campus.",
                    new FollowUp("How could I book a room for my visiting friend?",
                        "You can email the Conference Center reservations team."
                            + "\n\nThe email is reservations@dukekunshan.edu.cn."
                            + "\n\nAsk them about current rates and any offers for DKU students."))),
            new Topic("Is there anything here for students?",
                "Students come here for university events, too.")),
        new Profile("delivery_1", "Jiang", "Game Author",
            "Oh hi!",
            "Bye! I hope you are enjoying this game!",
            "Good bye.",
            new Topic("What are you doing here?",
                "I'm picking up my food delivery."
                    + "\n\nOrders are usually left in these delivery cabinets, so we can come and grab them when we're free.",
                new FollowUp("Where else can I get food on campus?",
                    "There are dining options around campus too."
                        + "\n\nYou should keep exploring—you'll probably run into them soon!"),
                new FollowUp("So what did you order?",
                    "That's classified information."
                        + "\n\nBut it smells pretty good, doesn't it?"))),
        new Profile("lake_1", "Leo", "Student",
            "Hey! Watch your step—I'm still figuring out how to stop this thing!",
            "Alright, back to practice. See you around!",
            "See you around!",
            new Topic("Do you skateboard here often?",
                "Pretty often! I like practicing around the lake when I have some free time."
                    + "\n\nThe view is nice, and it's a good way to take a break from studying.",
                new FollowUp("Are you any good at it?",
                    "Well... I can stay on the board most of the time. That counts, right?")),
            new Topic("What do students usually do around here?",
                "It's a nice place to hang out between classes."
                    + "\n\nSome people take walks around the lake, chat with friends, or just sit here and enjoy the view."
                    + "\n\nThe lake view and lighting here is so beautiful in nighttime!")),
        new Profile("library_2", "Lynn", "Student",
            "Hi! It's such a nice day, so I thought I'd bring my book outside and read for a while.",
            "Thanks!",
            "Enjoy your book!",
            new Topic("Did you get that book from the Library?",
                "Yep! I just borrowed it from the DKU Library."
                    + "\n\nStudents can use their DKU Card to check out books at the library.",
                new FollowUp("How long can you keep it?",
                    "For regular books, students can usually keep them for eight weeks."
                        + "\n\nYou can also renew them as long as they meet the Library's renewal rules."))),
        new Profile("security_1", "Officer Chen", "Campus Security",
            "Hello! I'm Officer Chen with Campus Security."
                + "\n\nEnjoy your tour, and remember that we're here if you ever need help on campus.",
            "You're welcome. Stay safe!",
            "Thanks! Bye!",
            new Topic("Who should I call if there's an emergency?",
                "Call the DKU Campus Emergency Hotline at 0512-3665-7110."
                    + "\n\nIt's the main number to remember if you need urgent help on campus.",
                new FollowUp("What about an emergency off campus?",
                    "For public emergency services in China, call 110 for police, 120 for an ambulance, or 119 for fire emergencies.")),
            new Topic("Where can I enter or leave campus?",
                "DKU has several campus entrances."
                    + "\n\nThe North Gate is here on Chuanshi Road, the South Gate is on Duke Avenue, and the West Gate is on Wuhan University Road.",
                new FollowUp("What do I need when entering campus?",
                    "Students should be ready to verify their identity when entering campus."
                        + "\n\nMake sure you have your student identification with you and follow the instructions of Campus Security.")),
            new Topic("What if I want to bring a visitor to campus?",
                "DKU has an Access and Visitor Management System."
                    + "\n\nYou can register a visitor and share an invitation link with them before they arrive.",
                new FollowUp("Where can I register my visitor?",
                    "You can use DKU's online Access and Visitor Management System."
                        + "\n\nhttps://eaccess.dukekunshan.edu.cn/web/wechat.html#/login"
                        + "\n\nIt's a good idea to complete the registration before your guest arrives at campus."))),
        new Profile("library_1", "Tina", "Innovation Hub Volunteer",
            "Hi! I'm Tina, a volunteer at the Innovation Hub."
                + "\n\nAre you interested in making something?",
            "If you ever have an idea you want to bring to life, come visit us."
                + "\n\nMaybe your next project starts here!",
            "Thanks! I'll come by sometime!",
            new Topic("What is the Innovation Hub?",
                "It's a space where students can turn ideas into real projects."
                    + "\n\nYou can work on prototypes, learn new tools, join workshops, or just come in with an idea and figure out how to build it!",
                new FollowUp("What kind of projects can I make?",
                    "All kinds! Students work on things like interactive devices, robotics, digital fabrication, AR and VR projects, and other creative technology."
                        + "\n\nYou don't have to be an expert to get started.")),
            new Topic("What facilities are available here?",
                "There are several different workspaces."
                    + "\n\nThe Open Studio in LIB 1029 is great for project assembly and basic prototyping, while the Fab Studio in LIB 1028 has tools for things like soldering, laser cutting, CNC, and 3D printing.",
                new FollowUp("Can I just walk in and use the equipment?",
                    "It depends on the space and equipment."
                        + "\n\nSome areas have general access, while others require a reservation, safety training, or staff supervision."
                        + "\n\nIt's always a good idea to check the Innovation Hub website before starting a project."))),
        new Profile("community_west_1", "Wang", "Student",
            "Hey! Looking for something to eat? You've come to the right place."
                + "\n\nThe cafeteria has three floors, so choosing what to eat might actually be the hardest part!",
            "I'm getting hungry just talking about food. Bye!",
            "Thanks! Enjoy your meal!",
            new Topic("What's on the first floor?",
                "The first floor has lots of quick and casual options."
                    + "\n\nYou can get noodles, Leijiao mixed rice, egg waffles, or something sweet from the mini-candy shop."
                    + "\n\nThere's also a FamilyMart if you just want a drink, snack, or something quick.",
                new FollowUp("What about the second floor?",
                    "Head upstairs if you want something different!"
                        + "\n\nThe second floor has a Western restaurant, a Hong Kong-style restaurant, and a Halal restaurant.",
                    new FollowUp("And what's on the third floor?",
                        "The third floor is the Chinese restaurant."
                            + "\n\nIt's a good option if you're looking for a more traditional Chinese meal.",
                        new FollowUp("Any recommendations?",
                            "If you're new here, try something from each floor eventually!"
                                + "\n\nExploring the cafeteria is practically part of the DKU experience."))))),
        new Profile("wdr_1", "Ashley", "Student",
            "Hi! I'm heading into WDR for a professor's office hours."
                + "\n\nI have a few questions about one of my classes.",
            "I should get going—office hours are about to start. See you around!",
            "See you around!",
            new Topic("What are office hours?",
                "They're times when professors are available to meet with students."
                    + "\n\nYou can ask questions about the course, discuss something you didn't understand in class, or just talk about what you're learning.",
                new FollowUp("Do you need an appointment?",
                    "It depends on the professor."
                        + "\n\nSome have drop-in office hours, while others may ask you to make an appointment first.")),
            new Topic("Do you come to WDR often?",
                "Pretty often!"
                    + "\n\nBesides meeting professors here, I also come to WDR to do experiments in the biology lab.")),
        new Profile("innovation_1", "Prof. Tian", "Professor in Data Science",
            "Hello! I'm Professor Tian."
                + "\n\nI teach COMPSCI 201: Introduction to Programming and Data Structure."
                + "\n\nAre you interested in learning more about the course?",
            "That's all for now. Enjoy your time on campus!",
            "Goodbye, professor!",
            new Topic("When and where does COMPSCI 201 meet?",
                "Our lectures are held every Monday and Wednesday from 12:00 to 2:30 PM, at IB 2028."
                    + "\n\nWe also have lab sessions on Thursday, where students get more hands-on programming practice."),
            new Topic("What do students learn in this course?",
                "We start with Java and object-oriented programming."
                    + "\n\nThen we move on to data structures and algorithms—things like linked lists, stacks, "
                    + "queues, trees, hash tables, sorting, and graphs."
                    + "\n\nThere's quite a lot to explore!"),
            new Topic("Will we have a quiz today?", "No quiz for today!")),
        new Profile("innovation_2", "Gong", "Game Author",
            "Hello! Welcome to the DKU Campus Tour!"
                + "\n\nThis mini game was created as our COMPSCI 201 Final Project."
                + "\n\nFeel free to explore the campus, discover different locations, and learn more about DKU along the way.",
            "Enjoy your tour!",
            "Got it. Thanks!",
            new Topic("Where am I now?",
                "We are standing in front of the Innovation Building, or IB, near the southwest side of campus.",
                new FollowUp("How large is the campus?",
                    "DKU's campus covers about 200 acres—that's roughly 810,000 square meters!"
                        + "\n\nYou can press 'Tab' to open the full campus map."
                        + "\n\nAs you explore, the game will also keep track of the areas you have discovered."),
                new FollowUp("What's inside the Innovation Building?",
                    "The Innovation Building is home to classrooms, labs and faculty offices."
                        + "\n\nYou can inspect the interactive marker nearby to learn more!")),
            new Topic("How can I learn more about the campus?",
                "Explore! As you wander around campus, you'll meet other people you can talk to and find interactive landmarks near important buildings."
                    + "\n\nPress 'Q' when you see an interaction prompt to talk or inspect and discover more about DKU.")),
        new Profile("ccte_1", "Zack", "Student",
            "Hi! Welcome to Community Center East, or CCTE."
                + "\n\nA lot of student services are located here, but there are also some fun things happening inside!",
            "No problem! CCTE has a lot of useful resources, so it's a good building to remember.",
            "Thanks! I'll take a look around.",
            new Topic("What can I find inside?",
                "Quite a lot! There's the Performance Café, the Front Desk, Campus Clinic, Counseling and Wellness Services, and several other student support offices.",
                new FollowUp("What's the Performance Café?",
                    "It's a casual event space where you can often find talks, workshops, and live performances."
                        + "\n\nSometimes student bands perform there too, so it's worth checking out when there's an event!"),
                new FollowUp("What can the Front Desk help me with?",
                    "The Front Desk is a useful place to start if you need help with everyday campus questions."
                        + "\n\nIf you're not sure where to go or who to contact, or if you lost your student card, you can ask the staff there for help."),
                new FollowUp("What if I'm feeling sick?",
                    "You can visit the Campus Clinic on the fourth floor."
                        + "\n\nThey provide basic medical care and can help with referrals if you need further medical attention.",
                    new FollowUp("How can I contact the Campus Clinic?",
                        "You can call the Campus Clinic at 0512-3665-7228 or email campushealth@dukekunshan.edu.cn.")),
                new FollowUp("Is there any mental health support here?",
                    "Yes. Counseling and Wellness Services, or CAWS, is on the fourth floor."
                        + "\n\nStudents can go there for counseling, mental health support, and wellness resources.",
                    new FollowUp("How can I contact CAWS?",
                        "You can call CAWS at 0512-3665-7829 or email caws@dukekunshan.edu.cn.")))),
        new Profile("academic_1", "Ryan", "Student",
            "Hey! I just got out of class."
                + "\n\nI think my brain needs a break after that one.",
            "Thanks! Bye-bye.",
            "Bye! Good luck with your classes!",
            new Topic("What class did you just have?",
                "My Chemistry class."
                    + "\n\nIt was two and a half hours long, so I'm definitely ready to get up, walk around, and take a break.",
                new FollowUp("What are you going to do now?",
                    "I'm going to grab some snacks and coffee from NeverMind Café first."
                        + "\n\nI have another class later, so this is my chance to recharge!",
                    new FollowUp("Where is NeverMind Café?",
                        "It's right here on the first floor of the Academic Building."
                            + "\n\nIt's pretty convenient when you want to grab a coffee or a quick snack between classes."))),
            new Topic("What's a typical day like for you?",
                "It really depends on the day."
                    + "\n\nI usually have a few classes, find somewhere to study between them, grab food with friends, and work on assignments in the evening.",
                new FollowUp("Do you have classes every weekday?",
                    "Not usually! At DKU, regular classes are mainly scheduled from Monday through Thursday."
                        + "\n\nFriday is usually left open for things outside regular classes, so students can spend time on research, student clubs, campus activities, or other projects.",
                    new FollowUp("What do you usually do on Fridays?",
                        "I usually catch up on some work and spend time on club activities."
                            + "\n\nIf I'm working on a research project, Friday is also a good time to meet with my team or get some work done."))),
            new Topic("Do you have a favorite place to study?",
                "I usually go to the Library when I really need to focus."
                    + "\n\nBut if I'm working with friends, we might find an empty classroom or a common space instead.")),
        new Profile("field_1", "Jason", "Student",
            "Hey! Just getting a few laps in.",
            "Thanks! I've still got a few laps to go!",
            "I'll let you get back to your run. See you!",
            new Topic("Do you run here often?",
                "Pretty often! I like coming to the track when I have some free time."
                    + "\n\nIt's a nice way to clear my head after studying.",
                new FollowUp("What else happens on the field?",
                    "You'll see all kinds of activities here—soccer, Ultimate Frisbee, running, and sometimes other sports or competitions."))),
        new Profile("landmark_1", "Ethan", "Student",
            "Hey! I'm just waiting for a friend."
                + "\n\nWe're heading out for dinner together.",
            "See you around!",
            "Nice. See you around!",
            new Topic("Where are you going?",
                "We haven't completely decided yet!"
                    + "\n\nWe're meeting here first, then we'll get a ride from the South Gate and find somewhere good to eat.",
                new FollowUp("Do you usually meet here?",
                    "Sometimes!"
                        + "\n\nThe South Gate is pretty convenient when we're heading off campus, and the Landmark Tower makes this an easy meeting spot.")),
            new Topic("Are you looking at the tower?",
                "Yeah!"
                    + "\n\nI've walked past it so many times, but it's actually pretty cool when you stop and look at it.")),
        new Profile("employee_1", "Ms. Yang", "DKU Faculty",
            "Hi! I'm just taking my kid out for a little walk around the courtyard.",
            "Thanks! You too!",
            "Sounds nice! Have a great day!",
            new Topic("Do you live here on campus?",
                "Yes, we live here in the Employee Center."
                    + "\n\nIt's really convenient for faculty with families—I'm close to work, and we can enjoy the campus environment together.",
                new FollowUp("Is it a good place for kids?",
                    "Definitely! There's even a small children's playground right here in the courtyard."
                        + "\n\nMy kid loves spending time there after school."))),
        new Profile("residence_1", "Maya", "Resident Assistant",
            "Hi! I'm Maya, one of the Resident Assistants here."
                + "\n\nWelcome to the residence halls! For many students, this is where campus life really starts to feel like home.",
            "You're welcome! Enjoy your time in the residence halls!",
            "Thanks! See you around!",
            new Topic("What's it like living in the residence halls?",
                "It's pretty convenient! You live close to classes and campus facilities, and you're surrounded by other students."
                    + "\n\nIt's also a great way to meet people and become part of the DKU community.",
                new FollowUp("What facilities are available here?",
                    "Besides the student rooms, the residence halls have shared spaces for everyday life, such as lounges, study areas, laundry facilities, shared kitchens and fridges, and other common spaces."
                        + "\n\nThey're useful whether you want to study, relax, or spend time with friends.")),
            new Topic("What does a Resident Assistant do?",
                "RAs are students who help support the residential community."
                    + "\n\nYou can come to us if you have questions about residence life, need help with a problem, or just aren't sure who to contact.",
                new FollowUp("Do you organize activities too?",
                    "Yes! Residence Life organizes community activities throughout the year."
                        + "\n\nRAs may host social events, games, workshops, or other activities that give residents a chance to meet their neighbors and take a break from studying.")),
            new Topic("Any advice for someone new to dorm life?",
                "Get to know the people around you! Say hi to your neighbors, join some residence activities, and don't be afraid to ask your RA for help."
                    + "\n\nLiving on campus is a lot more fun when you take part in the community.")),
        new Profile("sports_1", "Alicia", "Student",
            "Hey! I just finished my strength workout."
                + "\n\nI'm exhausted, but it feels good!",
            "Thanks! I'm heading off to recover from that workout. See you around!",
            "Enjoy the rest of your day!",
            new Topic("Do you come to the Sports Complex often?",
                "All the time! I usually come here for strength training, but I also do cardio and sometimes join dance activities."
                    + "\n\nThere's always something different to do.",
                new FollowUp("What facilities are inside?",
                    "There's a fitness center with strength and cardio equipment, an indoor swimming pool, basketball and badminton courts, a running track, and spaces for activities like dance and group exercise."
                        + "\n\nThere's a lot more inside than you might expect!")),
            new Topic("What's your usual workout routine?",
                "I normally start with some cardio, then move on to strength training."
                    + "\n\nOn other days, I might go dancing instead. It depends on how much energy I have!",
                new FollowUp("Do I have to be on a sports team to use the facilities?",
                    "No! The Sports Complex isn't only for varsity athletes."
                        + "\n\nRegular students can use many of the facilities for exercise and recreation too."
                        + "\n\nJust make sure to follow the rules and opening hours for each space.")))
    );

    static Profile gateGuard(CampusPerimeter.Gate gate) {
        return new Profile(gate.guardId(), gate == CampusPerimeter.SOUTH ? "南门保安" : "西门保安",
                "Campus Security", "你好，这里是校园" + gate.chinese() + "。需要帮你指路吗？", "慢走，校园里见。",
                "谢谢，再见", new Topic("另外两个校门在哪里？",
                "北门通向传是路，南门通向杜克大道，西门通向武汉大学路。"),
                new Topic("从这里去哪最方便？", gate == CampusPerimeter.SOUTH
                        ? "沿广场往北可以到图书馆和社区中心。" : "往里沿着步道走，可以到会议中心和湖心亭。"));
    }

    public static Profile profile(int index) {
        return PROFILES.get(index);
    }

    /**
     * Generate branches from topic lists without writing a node ID for each topic by hand.
     * start -> advice_i -> followup_i -> further follow-up branches, or goodbye.
     * Character questions appear in topic order; scroll to see additional options.
     */
    public static List<DialogueNode> dialogue(Profile profile) {
        List<DialogueNode> nodes = new ArrayList<>();
        List<DialogueOption> openingOptions = new ArrayList<>();
        for (int i = 0; i < profile.topics.size(); i++) {
            Topic topic = profile.topics.get(i);
            String answerId = "advice_" + i;
            openingOptions.add(new DialogueOption(topic.question, answerId));

            for (int j = 0; j < topic.followUps.size(); j++) {
                FollowUp followUp = topic.followUps.get(j);
                if (!followUp.answer.isBlank()) {
                    addFollowUpNodes(nodes, followUp, followUpId(i, j), topic, i, j, profile);
                }
            }
            nodes.add(new DialogueNode(answerId, topic.answer,
                topicOptions(topic, i, -1, profile).toArray(new DialogueOption[0])));
        }

        openingOptions.add(new DialogueOption(profile.endConversationOption, "goodbye"));
        nodes.add(new DialogueNode("start", profile.greeting,
            openingOptions.toArray(new DialogueOption[0])));
        nodes.add(new DialogueNode("goodbye", profile.farewell));
        return List.copyOf(nodes);
    }

    private static void addFollowUpNodes(List<DialogueNode> nodes, FollowUp followUp, String nodeId,
                                        Topic topic, int topicIndex, int rootIndex, Profile profile) {
        List<DialogueOption> options = new ArrayList<>();
        for (int i = 0; i < followUp.followUps.size(); i++) {
            FollowUp child = followUp.followUps.get(i);
            if (!child.answer.isBlank()) {
                String childId = nodeId + "_child_" + i;
                options.add(new DialogueOption(child.question, childId));
                addFollowUpNodes(nodes, child, childId, topic, topicIndex, rootIndex, profile);
            }
        }
        options.addAll(topicOptions(topic, topicIndex, rootIndex, profile));
        nodes.add(new DialogueNode(nodeId, followUp.answer, options.toArray(new DialogueOption[0])));
    }

    private static String followUpId(int topicIndex, int followUpIndex) {
        return "followup_" + topicIndex + (followUpIndex == 0 ? "" : "_" + followUpIndex);
    }

    private static List<DialogueOption> topicOptions(Topic topic, int topicIndex,
                                                    int excludedFollowUp, Profile profile) {
        List<DialogueOption> options = new ArrayList<>();
        for (int j = 0; j < topic.followUps.size(); j++) {
            FollowUp followUp = topic.followUps.get(j);
            if (j != excludedFollowUp && !followUp.answer.isBlank()) {
                options.add(new DialogueOption(followUp.question, followUpId(topicIndex, j)));
            }
        }
        options.add(new DialogueOption("Other topics", "start", true));
        options.add(new DialogueOption(profile.endConversationOption, "goodbye"));
        return options;
    }
}

