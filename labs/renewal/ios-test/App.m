#if __has_include(<UIKit/UIKit.h>) && !defined(NATRO_LLVM)
#import <UIKit/UIKit.h>
#import <QuartzCore/QuartzCore.h>
#import <CommonCrypto/CommonDigest.h>
#elif defined(NATRO_XCODE)
#error "iPhone SDK headers are required"
#else
#import "Interface.h"
#endif
#include "Mark.h"

static UIColor *Color(unsigned rgb) {
    return [UIColor colorWithRed:((rgb >> 16) & 255) / 255.0
                          green:((rgb >> 8) & 255) / 255.0
                           blue:(rgb & 255) / 255.0 alpha:1];
}

static UIFont *Type(CGFloat size, CGFloat weight) {
    return [[UIFontMetrics defaultMetrics] scaledFontForFont:
            [UIFont systemFontOfSize:size weight:weight]];
}

static UILabel *Caption(NSString *content, CGFloat size, CGFloat weight, unsigned color) {
    UILabel *label = [[UILabel alloc] init];
    label.text = content;
    label.numberOfLines = 0;
    label.font = Type(size, weight);
    label.adjustsFontForContentSizeCategory = YES;
    label.textColor = Color(color);
    return label;
}

static UIStackView *Column(NSArray *rows, CGFloat spacing) {
    UIStackView *column = [[UIStackView alloc] initWithArrangedSubviews:rows];
    column.axis = UILayoutConstraintAxisVertical;
    column.spacing = spacing;
    return column;
}

static void Fill(UIView *view, UILayoutGuide *guide, CGFloat side, CGFloat vertical) {
    view.translatesAutoresizingMaskIntoConstraints = NO;
    [view.leadingAnchor constraintEqualToAnchor:guide.leadingAnchor constant:side].active = YES;
    [view.trailingAnchor constraintEqualToAnchor:guide.trailingAnchor constant:-side].active = YES;
    [view.topAnchor constraintEqualToAnchor:guide.topAnchor constant:vertical].active = YES;
    [view.bottomAnchor constraintEqualToAnchor:guide.bottomAnchor constant:-vertical].active = YES;
}

static NSString *CurrentMark(void) {
    // Hash the complete installed resource, including its CMS envelope.
    NSURL *file = [[NSBundle mainBundle] URLForResource:@"embedded" withExtension:@"mobileprovision"];
    if (!file || !file.isFileURL) return nil;
    __attribute__((objc_precise_lifetime)) NSData *profile =
        [NSData dataWithContentsOfURL:file options:NSDataReadingMappedIfSafe error:NULL];
    char text[MARK_LENGTH + 1];
    if (!mark_profile(profile.bytes, profile.length, text)) return nil;
    return [NSString stringWithUTF8String:text];
}

@interface NatroProfileScreen : UIViewController
@property(nonatomic,copy) NSString *mark;
@property(nonatomic,strong) UILabel *feedback;
@end

@implementation NatroProfileScreen
- (void)viewDidLoad {
    [super viewDidLoad];
    self.view.backgroundColor = Color(0x071427);
    UIScrollView *scroll = [[UIScrollView alloc] init];
    [self.view addSubview:scroll];
    Fill(scroll, self.view.safeAreaLayoutGuide, 0, 0);

    self.mark = CurrentMark();
    BOOL found = self.mark != nil;
    UILabel *brand = Caption(@"NATRO  /  TEST", 14, UIFontWeightBold, 0x6BE6D4);
    UILabel *title = Caption(@"Метка профиля", 31, UIFontWeightBold, 0xF3F8FF);
    UILabel *status = Caption(found ? @"Профиль прочитан" : @"Профиль недоступен",
                              15, UIFontWeightSemibold, found ? 0x6BE6D4 : 0xFFD088);
    UILabel *code = Caption(found ? self.mark : @"Нет метки", 29, UIFontWeightBold, 0xFFFFFF);
    if (found) {
        code.font = [UIFont monospacedSystemFontOfSize:34 weight:UIFontWeightSemibold];
        code.numberOfLines = 1;
        code.adjustsFontSizeToFitWidth = YES;
        code.minimumScaleFactor = 0.45;
        code.adjustsFontForContentSizeCategory = NO;
        code.accessibilityLabel = self.mark;
    }
    UILabel *detail = Caption(found
        ? @"Сверьте все 12 знаков с меткой Natro Test на экране Renewal Lab."
        : @"Не удалось прочитать встроенный профиль. Проверьте, что приложение подписано и установлено через SideStore.",
        16, UIFontWeightRegular, 0xCCDAEB);
    UIStackView *card = Column(@[status, code, detail], 16);
    card.backgroundColor = Color(0x122C49);
    card.layer.cornerRadius = 22;
    card.layoutMarginsRelativeArrangement = YES;
    card.layoutMargins = UIEdgeInsetsMake(22, 18, 22, 18);

    UIStackView *body = Column(@[brand, title, card], 22);
    if (found) {
        UIButton *button = [UIButton buttonWithType:UIButtonTypeSystem];
        [button setTitle:@"Скопировать метку" forState:UIControlStateNormal];
        [button setTitleColor:Color(0x092337) forState:UIControlStateNormal];
        button.backgroundColor = Color(0x6BE6D4);
        button.titleLabel.font = Type(17, UIFontWeightSemibold);
        button.titleLabel.adjustsFontSizeToFitWidth = YES;
        button.titleLabel.minimumScaleFactor = 0.4;
        button.layer.cornerRadius = 16;
        [button addTarget:self action:@selector(copyMark:) forControlEvents:UIControlEventTouchUpInside];
        [button.heightAnchor constraintGreaterThanOrEqualToConstant:56].active = YES;
        [body addArrangedSubview:button];
        self.feedback = Caption(@"Копируется только метка.", 14, UIFontWeightRegular, 0xA2B8D4);
        [body addArrangedSubview:self.feedback];
    }
    [body addArrangedSubview:Caption(
        @"Совпадение помогает найти профиль этой копии приложения. Само по себе оно не подтверждает продление.",
        15, UIFontWeightRegular, 0xA2B8D4)];
    NSString *version = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleShortVersionString"];
    NSString *build = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleVersion"];
    [body addArrangedSubview:Caption(
        [NSString stringWithFormat:@"Natro Test  ·  %@ (%@)", version, build],
        13, UIFontWeightSemibold, 0x8EA9CB)];
    [scroll addSubview:body];
    Fill(body, scroll.contentLayoutGuide, 22, 30);
    [body.widthAnchor constraintEqualToAnchor:scroll.frameLayoutGuide.widthAnchor constant:-44].active = YES;
}

- (void)copyMark:(UIButton *)sender {
    if (!self.mark) return;
    [[UIPasteboard generalPasteboard] setItems:@[@{@"public.utf8-plain-text": self.mark}]
                                      options:@{UIPasteboardOptionLocalOnly: @YES,
                                              UIPasteboardOptionExpirationDate:
                                                  [NSDate dateWithTimeIntervalSinceNow:120]}];
    self.feedback.text = @"Метка скопирована на 2 минуты.";
    self.feedback.textColor = Color(0x6BE6D4);
}
@end

@interface NatroScene : UIResponder <UIWindowSceneDelegate>
@property(nonatomic,strong) UIWindow *window;
@end
@implementation NatroScene
- (void)scene:(UIScene *)scene willConnectToSession:(UISceneSession *)session
     options:(UISceneConnectionOptions *)options {
    if (![scene isKindOfClass:[UIWindowScene class]]) return;
    self.window = [[UIWindow alloc] initWithWindowScene:(UIWindowScene *)scene];
    self.window.rootViewController = [[NatroProfileScreen alloc] init];
    [self.window makeKeyAndVisible];
}
@end

@interface NatroApp : UIResponder <UIApplicationDelegate>
@end
@implementation NatroApp
@end

int main(int argc, char **argv) {
    @autoreleasepool {
        return UIApplicationMain(argc, argv, nil, NSStringFromClass([NatroApp class]));
    }
}
