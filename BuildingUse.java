import java.awt.geom.Point2D;
import java.util.List;

/** Public rooms and conversation roles for the modeled first floors. */
final class BuildingUse {
    enum Zone { ACCESS, QUIET, EAST, WEST }
    record Space(String name, Zone zone) { }
    record Person(String role, String question, String reply, Zone zone) { }
    record Plan(String hall, String smallWing, List<Space> spaces, List<Person> people) { }

    private BuildingUse() { }

    static Plan forBuilding(String name) {
        return switch (name) {
            case "Library" -> plan("阅览大厅", "图书馆公共区",
                    List.of(east("IT 服务台"), access("借还书服务区"), west("新书与期刊阅览区"),
                            quiet("自习室"), quiet("小组预约室"), west("打印与制作区")),
                    person("IT 服务台工作人员", "电脑或校园网络有问题，去哪问？",
                            "IT 服务台在一楼东门附近。到现场前，可以先准备好设备型号和看到的错误信息。", Zone.EAST),
                    person("图书馆馆员", "哪里适合小组讨论？",
                            "可预订的小组空间最合适。一楼有预约自习室，开放阅览区适合安静阅读。", Zone.WEST));
            case "Academic Building" -> plan("教学楼门厅", "教学楼公共区",
                    List.of(access("课堂签到区"), quiet("普通教室 A"), quiet("普通教室 B"),
                            quiet("教学研讨室"), east("打印区")),
                    person("教学楼助教", "第一次来学术楼怎么找教室？",
                            "从西侧门厅进来先看教室编号和楼层。课程表里的 AB 指的就是学术楼。", Zone.WEST),
                    person("课后留堂的学生", "这里能做小组练习吗？",
                            "先看看教室是否有课。要长期使用一间房，可以查校园资源里的场地预约说明。", Zone.EAST));
            case "Innovation Building" -> plan("创新楼走廊", "教学与项目交流区",
                    List.of(west("西侧打印区"), quiet("项目教室"), quiet("普通教室"),
                            east("项目展台"), access("项目讨论区")),
                    person("项目学生", "计算与设计工作空间在这层吗？",
                            "创新中心的 Computation & Design 在二楼 IB 2049。一楼是教学和项目交流的过渡区。", Zone.WEST),
                    person("项目导师", "带着原型找谁讨论？",
                            "先把你要验证的想法写成一个问题。需要共创和原型制作时，可以查图书馆 LIB 1030 的创新中心。", Zone.EAST));
            case "WHU-DUKE Research Institute" -> plan("研究院大厅", "研究讨论区",
                    List.of(access("访客等候区"), quiet("项目会议室"), quiet("研究汇报室")),
                    person("研究助理", "第一次来参加研究汇报要注意什么？",
                            "核对邀请里的楼名、楼层和房号。到早了可以先在等候区整理问题。", Zone.ACCESS));
            case "Community Center W" -> plan("一楼用餐大厅", "餐饮公共区",
                    List.of(access("取餐档口"), east("邮件领取处"), west("餐饮服务区")),
                    person("食堂工作人员", "一楼和楼上都能吃饭吗？",
                            "CCTW 有三层餐饮空间。这层靠入口是取餐区域，找座位可以往用餐大厅走。", Zone.ACCESS),
                    person("邮件领取处工作人员", "信件和快递去哪领？",
                            "邮件领取处在西楼一层。不同包裹可能送到不同地点，先看自己的取件通知。", Zone.EAST));
            case "Community Center E" -> plan("活动大厅", "活动公共区",
                    List.of(access("活动咨询台"), east("活动准备室"), quiet("多功能活动室"), west("活动等候区")),
                    person("活动志愿者", "学生服务和诊所在同一层吗？",
                            "有些服务在楼上。校园诊所的公开房号是 E4200。具体活动集合点可以先核对通知。", Zone.ACCESS),
                    person("社团活动协助员", "我该在哪里签到？",
                            "到活动咨询台问当日安排。海报上的地点有时也会细分到东楼的某一层。", Zone.EAST));
            case "Conference Center" -> plan("会议中心门厅", "会务公共区",
                    List.of(access("会务接待区"), quiet("会议室"), quiet("小组会议室"), east("茶歇区")),
                    person("会议接待员", "我来听讲座，应该先去哪？",
                            "请先核对活动通知里的会场。需要签到的场次通常会在门厅给出指引。", Zone.ACCESS),
                    person("会议志愿者", "茶歇时还能留在会场吗？",
                            "看当日主办方安排。想继续交流，可以找会场外的公共休息区。", Zone.EAST));
            case "Sports Complex" -> plan("体育馆公共大厅", "运动服务区",
                    List.of(access("场馆服务台"), east("器材借用区"), west("课前集合区")),
                    person("场馆工作人员", "第一次来应该先做什么？",
                            "先确认场馆开放时间和活动地点。如果是团课，带上需要的装备，在公共大厅集合。", Zone.ACCESS),
                    person("运动活动协助员", "能直接去球场吗？",
                            "不同场地的开放和活动安排可能不同。先到场馆服务台问今天哪里有空。", Zone.EAST));
            case "Administration Building" -> plan("行政接待大厅", "接待公共区",
                    List.of(access("事务接待区"), quiet("来访洽谈室"), east("等候区")),
                    person("行政接待员", "我要找老师或部门，怎么问？",
                            "先准备部门名称和预约信息。确认办公地点后，再按约定的楼层和时间前往。", Zone.ACCESS));
            case "Visitor Center" -> plan("访客接待大厅", "访客等候区",
                    List.of(access("访客咨询区"), east("校园导览展示区")),
                    person("校园导览员", "第一次参观，适合先去哪？",
                            "从广场抬头可以看到地标塔。之后可以沿步道去图书馆，或者到湖边看看。", Zone.ACCESS));
            case "Service Building I", "Service Building II" -> plan("后勤公共区", "后勤接洽处",
                    List.of(access("后勤接洽处"), quiet("工单处理区")),
                    person("后勤值班员", "哪里可以反馈设施问题？",
                            "报修时请记下建筑名、房间或附近地标，以及问题发生的时间。", Zone.ACCESS));
            case "Graduate Student Center" -> plan("研究生公共客厅", "研究生公共区",
                    List.of(access("住宿咨询处"), quiet("活动室"), east("公共厨房")),
                    person("研究生住户", "这里适合约同学见面吗？",
                            "公共客厅适合见面和聊天。晚些时候交流时，记得照顾附近住户的休息。", Zone.ACCESS));
            case "Residence Hall", "Undergraduate Student Residence Courtyard I", "Undergraduate Student Residence Courtyard II",
                    "Undergraduate Student Residence Courtyard III", "Undergraduate Student Residence Courtyard IV" ->
                    plan("宿舍公共客厅", "宿舍公共客厅",
                            List.of(access("住宿求助台"), east("公共厨房"), west("洗衣区"), quiet("宿舍活动室"), west("宿舍打印区")),
                            person("宿舍助理", "一楼能做什么？",
                                    "一楼的公共空间可以做饭、洗衣或参加宿舍活动。宿舍事务先来求助台问。", Zone.ACCESS),
                            person("在公共客厅的住户", "想安静学习，推荐去哪？",
                                    "我会先找图书馆的自习空间。这边的客厅平时会有人做饭、等朋友或聊天。", Zone.QUIET));
            case "Faculty Residence Quad", "Employee Center Courtyard I", "Employee Center Courtyard II" ->
                    plan("住户公共门厅", "住户休息区",
                            List.of(access("住户会客区"), quiet("公共休息区")),
                            person("住户", "这里适合自由参观吗？",
                                    "这里主要是居住区。公共门厅可以短暂停留，参观校园可以往广场和图书馆走。", Zone.ACCESS));
            case "Duke Kunshan Observatory" -> plan("观测准备区", "观测准备区", List.of(),
                    person("观测活动志愿者", "看星星需要准备什么？",
                            "参加观测前先确认活动通知和天气。在暗处把屏幕调暗，也能帮助眼睛适应夜色。", Zone.ACCESS));
            case "Water Pavilion" -> plan("湖心亭", "湖景休息区", List.of(),
                    person("湖边写生的学生", "湖边哪个方向好看？",
                            "可以沿栈道回岸边，从另一个角度看倒影。湖心亭里能歇脚，也适合画几笔。", Zone.ACCESS));
            default -> throw new IllegalArgumentException("Missing building use: " + name);
        };
    }

    static double priority(Zone zone, Point2D p, List<Point2D> doors) {
        return switch (zone) {
            case EAST -> -p.getX();
            case WEST -> p.getX();
            case ACCESS -> distance(p, doors);
            case QUIET -> -distance(p, doors);
        };
    }

    private static double distance(Point2D p, List<Point2D> doors) {
        return doors.stream().mapToDouble(p::distanceSq).min().orElse(0);
    }

    private static Plan plan(String hall, String smallWing, List<Space> spaces, Person... people) {
        return new Plan(hall, smallWing, spaces, List.of(people));
    }

    private static Person person(String role, String question, String reply, Zone zone) {
        return new Person(role, question, reply, zone);
    }

    private static Space access(String name) { return new Space(name, Zone.ACCESS); }
    private static Space quiet(String name) { return new Space(name, Zone.QUIET); }
    private static Space east(String name) { return new Space(name, Zone.EAST); }
    private static Space west(String name) { return new Space(name, Zone.WEST); }
}
